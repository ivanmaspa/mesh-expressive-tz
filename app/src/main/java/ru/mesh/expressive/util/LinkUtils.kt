package ru.mesh.expressive.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

data class ExtractedLink(
    val start: Int,
    val end: Int,
    val displayUrl: String,
    val targetUrl: String
)

object LinkUtils {

    private val urlPattern = Regex(
        pattern = """(?:https?://|www\.)[^\s<>"'\u00AB\u00BB]+|(?:(?<=^)|(?<=[\s(\[\u00AB"']))(?:[a-zA-Z0-9-]+\.)+(?:[a-zA-Z]{2,10}/[^\s<>"'\u00AB\u00BB]*|(?:ru|com|org|net|edu|gov|su|io|me|be|cc|tv|by|kz|info|pro|site|online|app|dev|gle|ly|рф)(?=$|[\s.,;:!?)\]\u00BB"']))""",
        option = RegexOption.IGNORE_CASE
    )

    fun extractLinks(text: String): List<ExtractedLink> {
        if (text.isBlank()) return emptyList()
        val links = mutableListOf<ExtractedLink>()
        for (match in urlPattern.findAll(text)) {
            val start = match.range.first
            // Ignore email local-parts or host parts immediately after '@'
            if (start > 0 && text[start - 1] == '@') continue

            val trimmed = trimTrailingPunctuation(match.value)
            if (trimmed.isBlank()) continue
            // Require at least one dot in host and avoid bare "http://" without host
            val withoutScheme = trimmed
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
            if (!withoutScheme.contains('.') || withoutScheme.startsWith('.') || withoutScheme.endsWith('.')) {
                continue
            }

            links.add(
                ExtractedLink(
                    start = start,
                    end = start + trimmed.length,
                    displayUrl = trimmed,
                    targetUrl = normalizeUrl(trimmed)
                )
            )
        }
        return links
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun openUrlInDefaultBrowser(context: Context, rawUrl: String) {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
        }
    }

    private fun trimTrailingPunctuation(raw: String): String {
        var end = raw.length
        while (end > 0) {
            val ch = raw[end - 1]
            when {
                ch in ".,;:!?\"'\u00AB\u00BB<>`" -> end--
                ch == ')' -> {
                    val sub = raw.substring(0, end)
                    if (sub.count { it == ')' } > sub.count { it == '(' }) end-- else break
                }
                ch == ']' -> {
                    val sub = raw.substring(0, end)
                    if (sub.count { it == ']' } > sub.count { it == '[' }) end-- else break
                }
                ch == '}' -> {
                    val sub = raw.substring(0, end)
                    if (sub.count { it == '}' } > sub.count { it == '{' }) end-- else break
                }
                else -> break
            }
        }
        return raw.substring(0, end)
    }
}
