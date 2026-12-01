package ru.mesh.expressive.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.ai.LocalLlmManager
import ru.mesh.expressive.data.ai.PromptTemplate
import ru.mesh.expressive.ui.theme.ExpressiveBottomSheetShape
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

/**
 * Диалог выбора из двух пунктов при нажатии на кнопку «Для ИИ» (в ДЗ и в окне выполнения ЦДЗ):
 * 1. Локальная LLM (если включена в Настройках)
 * 2. Скопировать для нейросети (в чат другого приложения, как раньше)
 */
@Composable
fun AiActionChoiceDialog(
    isLocalLlmEnabled: Boolean,
    onDismiss: () -> Unit,
    onChooseLocalLlm: () -> Unit,
    onChooseCopyForExternalAi: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
        title = { Text("Помощь с заданием", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = {
                        if (isLocalLlmEnabled) {
                            onDismiss()
                            onChooseLocalLlm()
                        }
                    },
                    enabled = isLocalLlmEnabled,
                    shape = ExpressiveCardShape,
                    color = if (isLocalLlmEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = if (isLocalLlmEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Локальная LLM",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLocalLlmEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = if (isLocalLlmEnabled) {
                                    "Обработка на устройстве без отправки в сеть"
                                } else {
                                    "Отключено — включите в Настройках"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isLocalLlmEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        onDismiss()
                        onChooseCopyForExternalAi()
                    },
                    shape = ExpressiveCardShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Скопировать для нейросети",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Скопировать данные задания в буфер обмена для вставки в чат",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalAiAssistantSheet(
    subject: String,
    className: String,
    date: String,
    taskText: String,
    teacherComment: String = "",
    viewModel: MeshMainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val llmManager = remember(context) { LocalLlmManager(context.applicationContext) }
    val activeModel by viewModel.activeLlmModelFile.collectAsState()
    val contextTokens by viewModel.llmContextTokens.collectAsState()

    var templates by remember { mutableStateOf(llmManager.getAllTemplates(viewModel.sessionManager)) }
    var selectedTemplate by remember { mutableStateOf(templates.first()) }
    var showAddTemplateDialog by remember { mutableStateOf(false) }
    var includeTaskText by remember { mutableStateOf(true) }
    var includeTeacherComment by remember { mutableStateOf(teacherComment.isNotBlank()) }
    var includeOcrText by remember { mutableStateOf(true) }
    var attachedOcrText by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var responseText by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val extracted = llmManager.extractTextLocallyFromImage(uri)
                attachedOcrText = if (attachedOcrText.isBlank()) extracted else "$attachedOcrText\n$extracted"
                Toast.makeText(context, "Фото обработано локальным OCR", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = ExpressiveBottomSheetShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Локальная LLM",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeModel?.let { "Модель: $it" } ?: "Модель не выбрана (Настройки → Локальный ИИ)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Шаблон запроса",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { showAddTemplateDialog = true }) {
                    Text("+ Свой шаблон")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(templates, key = { it.id }) { tpl: PromptTemplate ->
                    FilterChip(
                        selected = tpl.id == selectedTemplate.id,
                        onClick = { selectedTemplate = tpl },
                        label = { Text(tpl.title) },
                        trailingIcon = if (tpl.isCustom) {
                            {
                                IconButton(
                                    onClick = {
                                        llmManager.deleteCustomTemplate(viewModel.sessionManager, tpl.id)
                                        templates = llmManager.getAllTemplates(viewModel.sessionManager)
                                        if (selectedTemplate.id == tpl.id) {
                                            selectedTemplate = templates.first()
                                        }
                                    },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Удалить", modifier = Modifier.size(14.dp))
                                }
                            }
                        } else null
                    )
                }
            }

            // Выбор материалов для контекста (ТЗ п. 6.2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = includeTaskText,
                    onClick = { includeTaskText = !includeTaskText },
                    label = { Text("Задание") }
                )
                if (teacherComment.isNotBlank()) {
                    FilterChip(
                        selected = includeTeacherComment,
                        onClick = { includeTeacherComment = !includeTeacherComment },
                        label = { Text("Комментарий") }
                    )
                }
                if (attachedOcrText.isNotBlank()) {
                    FilterChip(
                        selected = includeOcrText,
                        onClick = { includeOcrText = !includeOcrText },
                        label = { Text("OCR фото") }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { imagePicker.launch("image/*") },
                    shape = PillShape
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Фото (OCR)")
                }
                FilledTonalButton(
                    onClick = {
                        val prompt = llmManager.buildPrompt(
                            subject = subject,
                            className = className,
                            date = date,
                            taskText = if (includeTaskText) taskText else "",
                            teacherComment = if (includeTeacherComment) teacherComment else "",
                            attachedText = if (includeOcrText) attachedOcrText else "",
                            template = selectedTemplate
                        )
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("AI Prompt", prompt))
                        Toast.makeText(context, "Промпт скопирован", Toast.LENGTH_SHORT).show()
                    },
                    shape = PillShape
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Копировать промпт")
                }
            }

            if (attachedOcrText.isNotBlank()) {
                OutlinedTextField(
                    value = attachedOcrText,
                    onValueChange = { attachedOcrText = it },
                    label = { Text("Распознанный текст (OCR)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            }

            Button(
                onClick = {
                    if (isRunning) return@Button
                    isRunning = true
                    scope.launch {
                        val prompt = llmManager.buildPrompt(
                            subject = subject,
                            className = className,
                            date = date,
                            taskText = if (includeTaskText) taskText else "",
                            teacherComment = if (includeTeacherComment) teacherComment else "",
                            attachedText = if (includeOcrText) attachedOcrText else "",
                            template = selectedTemplate
                        )
                        responseText = llmManager.generateLocalResponse(
                            prompt = prompt,
                            activeModelFileName = activeModel,
                            contextWindowTokens = contextTokens
                        )
                        isRunning = false
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = PillShape,
                enabled = !isRunning
            ) {
                if (isRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Обработка на устройстве...")
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Запустить локально", fontWeight = FontWeight.Bold)
                }
            }

            if (!responseText.isNullOrBlank()) {
                Surface(
                    shape = ExpressiveCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = responseText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    if (showAddTemplateDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newInstruction by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTemplateDialog = false },
            title = { Text("Новый шаблон запроса") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newInstruction,
                        onValueChange = { newInstruction = it },
                        label = { Text("Инструкция для модели") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newTitle.isNotBlank() && newInstruction.isNotBlank(),
                    onClick = {
                        val added = llmManager.addCustomTemplate(viewModel.sessionManager, newTitle, newInstruction)
                        templates = llmManager.getAllTemplates(viewModel.sessionManager)
                        selectedTemplate = added
                        showAddTemplateDialog = false
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTemplateDialog = false }) { Text("Отмена") }
            }
        )
    }
}
