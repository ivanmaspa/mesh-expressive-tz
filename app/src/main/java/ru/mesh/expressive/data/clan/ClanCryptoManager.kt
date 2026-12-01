package ru.mesh.expressive.data.clan

import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import ru.mesh.expressive.data.model.ClanDeltaPacket
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Криптографический модуль кланов (E2EE без центрального сервера):
 * - Генерация ключей клана и идентификаторов участников
 * - AES-256-GCM шифрование дельта-пакетов + GZIP сжатие
 * - HMAC-SHA256 подпись пакетов и проверка хеша ответа API дневника
 * - Invite Deep Link (`mesh-clan://join?...`)
 */
object ClanCryptoManager {
    private val secureRandom = SecureRandom()
    private val gson = Gson()

    data class InvitePayload(
        val clanId: String,
        val name: String,
        val city: String,
        val secretBase64: String,
        val ownerMemberId: String,
        val publicKeyHex: String
    )

    fun generateRandomHex(bytesCount: Int = 16): String {
        val bytes = ByteArray(bytesCount)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateClanSecretBase64(): String {
        val key = ByteArray(32)
        secureRandom.nextBytes(key)
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun signPacket(packet: ClanDeltaPacket, secretBase64: String): String {
        val canonical = "${packet.packetId}|${packet.clanId}|${packet.senderMemberId}|${packet.action}|" +
            "${packet.simpleAvg}|${packet.weightedAvg}|${packet.marksCount}|${packet.apiDigestHash}|${packet.timestamp}"
        return hmacSha256Hex(canonical, secretBase64)
    }

    fun verifyPacketSignature(packet: ClanDeltaPacket, secretBase64: String): Boolean {
        if (packet.signatureHex.isBlank()) return false
        val expected = signPacket(packet.copy(signatureHex = ""), secretBase64)
        return MessageDigest.isEqual(
            expected.toByteArray(StandardCharsets.UTF_8),
            packet.signatureHex.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun hmacSha256Hex(data: String, secretBase64: String): String {
        val keyBytes = Base64.decode(secretBase64, Base64.DEFAULT)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        val raw = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }

    /**
     * Сжимает и шифрует дельта-пакет (AES-256-GCM). Для публичных релеев пакет выглядит как шум.
     */
    fun encryptPacket(packet: ClanDeltaPacket, secretBase64: String): String {
        val signed = packet.copy(signatureHex = signPacket(packet, secretBase64))
        val jsonBytes = gson.toJson(signed).toByteArray(StandardCharsets.UTF_8)
        val compressed = gzipCompress(jsonBytes)

        val keyBytes = Base64.decode(secretBase64, Base64.DEFAULT)
        val iv = ByteArray(12)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(compressed)

        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptPacket(encryptedBase64: String, secretBase64: String): ClanDeltaPacket? {
        return try {
            val combined = Base64.decode(encryptedBase64, Base64.DEFAULT)
            if (combined.size <= 12) return null
            val iv = combined.copyOfRange(0, 12)
            val ciphertext = combined.copyOfRange(12, combined.size)

            val keyBytes = Base64.decode(secretBase64, Base64.DEFAULT)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            val compressed = cipher.doFinal(ciphertext)
            val json = String(gzipDecompress(compressed), StandardCharsets.UTF_8)
            val packet = gson.fromJson(json, ClanDeltaPacket::class.java) ?: return null
            if (!verifyPacketSignature(packet, secretBase64)) return null
            packet
        } catch (_: Exception) {
            null
        }
    }

    fun buildInviteDeepLink(
        clanId: String,
        name: String,
        city: String,
        secretBase64: String,
        ownerMemberId: String,
        publicKeyHex: String
    ): String {
        return Uri.Builder()
            .scheme("mesh-clan")
            .authority("join")
            .appendQueryParameter("id", clanId)
            .appendQueryParameter("name", name)
            .appendQueryParameter("city", city)
            .appendQueryParameter("key", secretBase64)
            .appendQueryParameter("owner", ownerMemberId)
            .appendQueryParameter("pub", publicKeyHex)
            .build()
            .toString()
    }

    fun parseInviteDeepLink(rawLink: String): InvitePayload? {
        return try {
            val uri = Uri.parse(rawLink.trim())
            if (uri.scheme != "mesh-clan" || uri.host != "join") return null
            val clanId = uri.getQueryParameter("id")?.takeIf { it.isNotBlank() } ?: return null
            val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: return null
            val city = uri.getQueryParameter("city").orEmpty().ifBlank { "Москва" }
            val secret = uri.getQueryParameter("key")?.takeIf { it.isNotBlank() } ?: return null
            val owner = uri.getQueryParameter("owner")?.takeIf { it.isNotBlank() } ?: return null
            val pub = uri.getQueryParameter("pub").orEmpty().ifBlank { sha256Hex(clanId) }
            InvitePayload(
                clanId = clanId,
                name = name,
                city = city,
                secretBase64 = secret,
                ownerMemberId = owner,
                publicKeyHex = pub
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun gzipCompress(data: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(data) }
        return baos.toByteArray()
    }

    private fun gzipDecompress(data: ByteArray): ByteArray {
        val bais = ByteArrayInputStream(data)
        return GZIPInputStream(bais).use { it.readBytes() }
    }
}
