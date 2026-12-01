package ru.mesh.expressive.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.SubjectSummary
import java.io.File
import java.io.FileOutputStream

enum class ExportFormat(val label: String, val ext: String, val mimeType: String) {
    TXT("Текст (.txt)", "txt", "text/plain"),
    MARKDOWN("Markdown (.md)", "md", "text/markdown"),
    PDF("PDF (.pdf)", "pdf", "application/pdf")
}

object ExportManager {

    fun formatSchedule(
        title: String,
        lessonsByDate: Map<String, List<LessonScheduleItem>>,
        format: ExportFormat
    ): String {
        val sb = StringBuilder()
        if (format == ExportFormat.MARKDOWN) {
            sb.appendLine("# $title")
            sb.appendLine()
            lessonsByDate.forEach { (date, lessons) ->
                sb.appendLine("## $date")
                if (lessons.isEmpty()) {
                    sb.appendLine("- Нет уроков")
                } else {
                    lessons.forEach { l ->
                        val room = if (l.room.isNotBlank()) " (каб. ${l.room})" else ""
                        val hw = if (l.homework.isNotBlank()) " — ДЗ: ${l.homework}" else ""
                        sb.appendLine("- **${l.timeRange}** | ${l.subject}$room$hw")
                    }
                }
                sb.appendLine()
            }
        } else {
            sb.appendLine(title)
            sb.appendLine("=".repeat(title.length.coerceAtMost(40)))
            sb.appendLine()
            lessonsByDate.forEach { (date, lessons) ->
                sb.appendLine("[$date]")
                if (lessons.isEmpty()) {
                    sb.appendLine("  Нет уроков")
                } else {
                    lessons.forEach { l ->
                        val room = if (l.room.isNotBlank()) " | каб. ${l.room}" else ""
                        sb.appendLine("  ${l.timeRange} | ${l.subject}$room")
                        if (l.homework.isNotBlank()) {
                            sb.appendLine("    ДЗ: ${l.homework}")
                        }
                    }
                }
                sb.appendLine()
            }
        }
        return sb.toString().trim()
    }

    fun formatHomework(
        title: String,
        items: List<HomeworkItem>,
        format: ExportFormat
    ): String {
        val sb = StringBuilder()
        if (format == ExportFormat.MARKDOWN) {
            sb.appendLine("# $title")
            sb.appendLine()
            items.forEach { hw ->
                val check = if (hw.isDone) "[x]" else "[ ]"
                val date = hw.dueDate.ifBlank { hw.date }
                sb.appendLine("- $check **${hw.subject}** ($date): ${hw.description.ifBlank { "Без описания" }}")
            }
        } else {
            sb.appendLine(title)
            sb.appendLine()
            items.forEach { hw ->
                val status = if (hw.isDone) "[Выполнено]" else "[Активно]"
                val date = hw.dueDate.ifBlank { hw.date }
                sb.appendLine("$status ${hw.subject} ($date)")
                sb.appendLine("  ${hw.description.ifBlank { "Без описания" }}")
                sb.appendLine()
            }
        }
        return sb.toString().trim()
    }

    fun formatMarks(
        title: String,
        subjects: List<SubjectSummary>,
        format: ExportFormat
    ): String {
        val sb = StringBuilder()
        if (format == ExportFormat.MARKDOWN) {
            sb.appendLine("# $title")
            sb.appendLine()
            sb.appendLine("| Предмет | Средний балл | Взвешенный | Оценки |")
            sb.appendLine("| --- | --- | --- | --- |")
            subjects.forEach { s ->
                val marksStr = s.marks.joinToString(", ") { it.value.toString() }.ifBlank { "—" }
                sb.appendLine("| ${s.subject} | ${"%.2f".format(s.getEffectiveAverage(false))} | ${"%.2f".format(s.getEffectiveAverage(true))} | $marksStr |")
            }
        } else {
            sb.appendLine(title)
            sb.appendLine()
            subjects.forEach { s ->
                val marksStr = s.marks.joinToString(", ") { it.value.toString() }.ifBlank { "нет оценок" }
                sb.appendLine("${s.subject}: ср. ${"%.2f".format(s.getEffectiveAverage(false))} (взвеш. ${"%.2f".format(s.getEffectiveAverage(true))})")
                sb.appendLine("  Оценки: $marksStr")
            }
        }
        return sb.toString().trim()
    }

    fun exportAndShare(
        context: Context,
        fileBaseName: String,
        contentText: String,
        format: ExportFormat
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val safeBase = fileBaseName.replace(Regex("[^a-zA-Z0-9а-яА-Я._-]"), "_")
        val outFile = File(exportDir, "$safeBase.${format.ext}")

        if (format == ExportFormat.PDF) {
            writePdf(outFile, contentText)
        } else {
            outFile.writeText(contentText, Charsets.UTF_8)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Экспорт (${format.label})"))
    }

    private fun writePdf(file: File, text: String) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            isAntiAlias = true
        }
        val lines = text.lines().flatMap { line ->
            if (line.length <= 78) listOf(line)
            else line.chunked(78)
        }
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var y = margin + 12f
        val lineHeight = 16f

        for (line in lines) {
            if (y > pageHeight - margin) {
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                y = margin + 12f
            }
            page.canvas.drawText(line, margin, y, paint)
            y += lineHeight
        }
        document.finishPage(page)
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
    }
}
