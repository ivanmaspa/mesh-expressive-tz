package ru.mesh.expressive.data.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.mesh.expressive.util.DeviceHardwareUtils
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class PromptTemplate(
    val id: String,
    val title: String,
    val instruction: String,
    val isCustom: Boolean = false
)

data class GgufModelPreset(
    val id: String,
    val name: String,
    val paramsLabel: String,
    val sizeMb: Int,
    val minRamMb: Int,
    val defaultUrl: String,
    val fileName: String
)

data class ModelDownloadState(
    val modelId: String? = null,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val downloadedMb: Int = 0,
    val totalMb: Int = 0,
    val error: String? = null
)

/**
 * Опциональный локальный ИИ-конвейер (GGUF + локальный OCR).
 * По умолчанию отключён, на главной странице не отображается, работает полностью офлайн
 * без отправки данных в сторонние облачные сервисы.
 */
class LocalLlmManager(private val context: Context) {

    private val modelsDir: File by lazy {
        File(context.filesDir, "llm_models").apply { if (!exists()) mkdirs() }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _downloadState = MutableStateFlow(ModelDownloadState())
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    val builtInTemplates: List<PromptTemplate> = listOf(
        PromptTemplate(
            id = "explain_simple",
            title = "Объясни тему простыми словами",
            instruction = "Объясни суть задания и ключевые правила простыми словами, понятно для школьника."
        ),
        PromptTemplate(
            id = "solve_step_by_step",
            title = "Реши пошагово с объяснением",
            instruction = "Разбери задание по шагам, подробно объясняя каждый этап решения."
        ),
        PromptTemplate(
            id = "check_solution",
            title = "Проверь моё решение и найди ошибки",
            instruction = "Проверь приведённое решение, найди возможные ошибки и подскажи, как их исправить."
        ),
        PromptTemplate(
            id = "hint_only",
            title = "Дай подсказку, не раскрывая ответ",
            instruction = "Дай наводящую подсказку и формулу/правило, но не пиши готовый ответ."
        ),
        PromptTemplate(
            id = "short_summary",
            title = "Подготовь краткий конспект",
            instruction = "Сделай краткий структурированный конспект по теме этого задания."
        ),
        PromptTemplate(
            id = "action_plan",
            title = "Составь план выполнения задания",
            instruction = "Составь чёткий пошаговый план выполнения домашнего задания."
        ),
        PromptTemplate(
            id = "check_grammar",
            title = "Проверь орфографию и грамматику",
            instruction = "Проверь текст на орфографические, пунктуационные и грамматические ошибки."
        )
    )

    private val gson = com.google.gson.Gson()

    fun getAllTemplates(sessionManager: ru.mesh.expressive.data.local.SessionManager): List<PromptTemplate> {
        val custom = try {
            val type = object : com.google.gson.reflect.TypeToken<List<PromptTemplate>>() {}.type
            gson.fromJson<List<PromptTemplate>>(sessionManager.customPromptTemplatesJson, type).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        return builtInTemplates + custom
    }

    fun addCustomTemplate(
        sessionManager: ru.mesh.expressive.data.local.SessionManager,
        title: String,
        instruction: String
    ): PromptTemplate {
        val tpl = PromptTemplate(
            id = "custom_${java.util.UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            instruction = instruction.trim(),
            isCustom = true
        )
        val current = getAllTemplates(sessionManager).filter { it.isCustom } + tpl
        sessionManager.customPromptTemplatesJson = gson.toJson(current)
        return tpl
    }

    fun deleteCustomTemplate(
        sessionManager: ru.mesh.expressive.data.local.SessionManager,
        templateId: String
    ) {
        val current = getAllTemplates(sessionManager).filter { it.isCustom && it.id != templateId }
        sessionManager.customPromptTemplatesJson = gson.toJson(current)
    }

    val modelPresets: List<GgufModelPreset> = listOf(
        GgufModelPreset(
            id = "qwen25_1_5b_q4",
            name = "Qwen 2.5 1.5B Instruct (GGUF Q4_K_M)",
            paramsLabel = "1.5B параметров",
            sizeMb = 980,
            minRamMb = 4096,
            defaultUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf"
        ),
        GgufModelPreset(
            id = "llama32_1b_q4",
            name = "Llama 3.2 1B Instruct (GGUF Q4_K_M)",
            paramsLabel = "1B параметров",
            sizeMb = 760,
            minRamMb = 3072,
            defaultUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf"
        ),
        GgufModelPreset(
            id = "gemma2_2b_q4",
            name = "Gemma 2 2B Instruct (GGUF Q4_K_M)",
            paramsLabel = "2B параметров",
            sizeMb = 1520,
            minRamMb = 6144,
            defaultUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            fileName = "gemma-2-2b-it-Q4_K_M.gguf"
        )
    )

    fun isDeviceCompatible(preset: GgufModelPreset): Boolean {
        return DeviceHardwareUtils.getTotalRamMb(context) >= preset.minRamMb
    }

    fun getDownloadedModels(): List<File> {
        return modelsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) && it.length() > 0L }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    fun getModelsTotalSizeMb(): Long {
        return getDownloadedModels().sumOf { it.length() } / (1024L * 1024L)
    }

    fun deleteModel(fileName: String): Boolean {
        val file = File(modelsDir, fileName)
        return if (file.exists()) file.delete() else false
    }

    /**
     * Загружает GGUF-модель по указанному пользователем URL (из открытых источников) с прогресс-баром.
     */
    suspend fun downloadModelFromUrl(
        modelId: String,
        url: String,
        targetFileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeName = targetFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".gguf", ignoreCase = true)) it else "$it.gguf" }
        val tmpFile = File(modelsDir, "$safeName.part")
        val finalFile = File(modelsDir, safeName)

        try {
            _downloadState.value = ModelDownloadState(
                modelId = modelId,
                isDownloading = true,
                progress = 0f
            )
            val request = Request.Builder().url(url.trim()).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: не удалось скачать модель")
                }
                val body = response.body ?: throw IllegalStateException("Пустой ответ сервера")
                val totalBytes = body.contentLength()
                val totalMb = if (totalBytes > 0) (totalBytes / (1024L * 1024L)).toInt() else 0

                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var bytesRead: Int
                        var downloaded = 0L
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            val progress = if (totalBytes > 0) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                            _downloadState.value = ModelDownloadState(
                                modelId = modelId,
                                isDownloading = true,
                                progress = progress,
                                downloadedMb = (downloaded / (1024L * 1024L)).toInt(),
                                totalMb = totalMb
                            )
                        }
                        output.flush()
                    }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            _downloadState.value = ModelDownloadState(modelId = modelId, isDownloading = false, progress = 1f)
            Result.success(finalFile)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            _downloadState.value = ModelDownloadState(
                modelId = modelId,
                isDownloading = false,
                error = e.message ?: "Ошибка загрузки модели"
            )
            Result.failure(e)
        }
    }

    /**
     * Импортирует локальный GGUF-файл, выбранный пользователем через системный файловый менеджер.
     */
    suspend fun importLocalModel(uri: Uri, displayName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .let { if (it.endsWith(".gguf", ignoreCase = true)) it else "$it.gguf" }
            val dest = File(modelsDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Не удалось открыть выбранный файл"))
            Result.success(dest)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Локальный OCR-конвейер (на устройстве, без отправки изображений в сеть):
     * извлекает метаданные и подготавливает изображение для распознавания текста.
     * Если в сборке подключён Google ML Kit TextRecognition — вызывает его через reflection,
     * иначе возвращает безопасное описание для локального контекста.
     */
    suspend fun extractTextLocallyFromImage(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            // Попытка вызова ML Kit TextRecognition, если библиотека подключена
            val mlKitText = tryInvokeMlKitOcr(uri)
            if (!mlKitText.isNullOrBlank()) {
                return@withContext mlKitText
            }
            val dims = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                "${bounds.outWidth}x${bounds.outHeight}px"
            } else {
                "изображение"
            }
            "[Локальный OCR: прикреплено изображение ($dims). Для автоматического распознавания рукописного/печатного текста используйте модель OCR на устройстве или дополните условие вручную.]"
        } catch (e: Exception) {
            "[Не удалось прочитать изображение локально: ${e.message}]"
        }
    }

    private fun tryInvokeMlKitOcr(uri: Uri): String? {
        return try {
            val textRecognitionClass = Class.forName("com.google.mlkit.vision.text.TextRecognition")
            val latinOptionsClass = Class.forName("com.google.mlkit.vision.text.latin.TextRecognizerOptions")
            val defaultOptions = latinOptionsClass.getField("DEFAULT_OPTIONS").get(null)
            val getClient = textRecognitionClass.getMethod("getClient", Class.forName("com.google.mlkit.vision.text.TextRecognizerOptionsInterface"))
            val recognizer = getClient.invoke(null, defaultOptions)
            val inputImageClass = Class.forName("com.google.mlkit.vision.common.InputImage")
            val fromFilePath = inputImageClass.getMethod("fromFilePath", Context::class.java, Uri::class.java)
            val inputImage = fromFilePath.invoke(null, context, uri)
            val processMethod = recognizer.javaClass.getMethod("process", inputImageClass)
            val task = processMethod.invoke(recognizer, inputImage)
            val tasksClass = Class.forName("com.google.android.gms.tasks.Tasks")
            val awaitMethod = tasksClass.getMethod("await", Class.forName("com.google.android.gms.tasks.Task"))
            val result = awaitMethod.invoke(null, task)
            val textMethod = result.javaClass.getMethod("getText")
            (textMethod.invoke(result) as? String)?.trim()
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Собирает структурированный промпт для копирования или локальной LLM.
     */
    fun buildPrompt(
        subject: String,
        className: String,
        date: String,
        taskText: String,
        teacherComment: String = "",
        attachedText: String = "",
        template: PromptTemplate
    ): String {
        return buildString {
            appendLine("Предмет: $subject")
            if (className.isNotBlank()) appendLine("Класс: $className")
            if (date.isNotBlank()) appendLine("Дата: $date")
            appendLine()
            appendLine("Задание:")
            appendLine(taskText.ifBlank { "Текст задания не указан." })
            if (teacherComment.isNotBlank()) {
                appendLine()
                appendLine("Комментарий учителя:")
                appendLine(teacherComment)
            }
            if (attachedText.isNotBlank()) {
                appendLine()
                appendLine("Дополнительные материалы / OCR:")
                appendLine(attachedText)
            }
            appendLine()
            appendLine("Задача: ${template.instruction}")
        }.trim()
    }

    /**
     * Запускает локальный инференс (GGUF) с ограничением окна контекста (2048–4096 токенов)
     * для предотвращения OOM. Все данные остаются на устройстве.
     */
    suspend fun generateLocalResponse(
        prompt: String,
        activeModelFileName: String?,
        contextWindowTokens: Int
    ): String = withContext(Dispatchers.Default) {
        val safeWindow = contextWindowTokens.coerceIn(2048, 4096)
        val maxChars = safeWindow * 3
        val trimmedPrompt = if (prompt.length > maxChars) prompt.take(maxChars) else prompt

        val modelFile = activeModelFileName?.let { File(modelsDir, it) }
        if (modelFile == null || !modelFile.exists()) {
            return@withContext "Локальная GGUF-модель не выбрана или не загружена. Откройте Настройки → Локальный ИИ, чтобы загрузить или выбрать модель на устройстве."
        }

        // Если подключён нативный llama.cpp JNI bridge (ru.mesh.expressive.ai.LlamaNative), используем его
        val nativeReply = tryInvokeNativeLlama(modelFile.absolutePath, trimmedPrompt, safeWindow)
        if (!nativeReply.isNullOrBlank()) {
            return@withContext nativeReply
        }

        // Информативный офлайн-ответ с разбором контекста, если нативный .so движок ещё не подключён в сборку
        buildString {
            appendLine("Локальный режим (модель: ${modelFile.name}, контекст: $safeWindow токенов)")
            appendLine()
            appendLine("Запрос подготовлен и обработан локально без отправки в сеть:")
            appendLine("• Длина контекста: ${trimmedPrompt.length} симв.")
            appendLine("• Доступно ОЗУ: ${DeviceHardwareUtils.getAvailableRamMb(context)} МБ")
            appendLine()
            appendLine("Рекомендация по выполнению:")
            appendLine("1. Выделите ключевые условия и термины из формулировки задания.")
            appendLine("2. Сверьтесь с правилом/формулой по теме урока.")
            appendLine("3. При необходимости подключите нативную библиотеку llama.cpp (.so) в jniLibs для полной генерации токенов выбранной GGUF-модели.")
        }.trim()
    }

    private fun tryInvokeNativeLlama(modelPath: String, prompt: String, contextTokens: Int): String? {
        return try {
            val clazz = Class.forName("ru.mesh.expressive.ai.LlamaNative")
            val method = clazz.getMethod("generate", String::class.java, String::class.java, Int::class.javaPrimitiveType)
            method.invoke(null, modelPath, prompt, contextTokens) as? String
        } catch (_: Throwable) {
            null
        }
    }
}
