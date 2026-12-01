package ru.mesh.expressive.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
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
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import ru.mesh.expressive.util.DeviceHardwareUtils
import ru.mesh.expressive.util.ExportFormat
import ru.mesh.expressive.util.ExportManager
import java.io.File

/**
 * Дополнительные секции настроек (Liquid Glass, опциональный локальный ИИ GGUF,
 * фильтр подгрупп, кланы города, экспорт данных в TXT/MD/PDF).
 */
fun LazyListScope.extendedSettingsSections(viewModel: MeshMainViewModel) {
    // 1. Liquid Glass (AGSL + Snapdragon 8 Gen 1+ / блокировка на Apple)
    item(key = "ext_liquid_glass") {
        LiquidGlassSettingsCard(viewModel = viewModel)
    }

    // 2. Локальный ИИ (строго опционально, по умолчанию выключен)
    item(key = "ext_local_llm") {
        LocalLlmSettingsCard(viewModel = viewModel)
    }

    // 3. Фильтр подгрупп
    item(key = "ext_subgroups") {
        SubgroupFilterSettingsCard(viewModel = viewModel)
    }

    // 4. Кланы города и приватность
    item(key = "ext_clans") {
        ClansPrivacySettingsCard(viewModel = viewModel)
    }

    // 5. Экспорт расписания, ДЗ и оценок (TXT / Markdown / PDF)
    item(key = "ext_export") {
        ExportSettingsCard(viewModel = viewModel)
    }
}

@Composable
private fun LiquidGlassSettingsCard(viewModel: MeshMainViewModel) {
    val isApple = remember { DeviceHardwareUtils.isAppleDevice() }
    val isSnapdragon8Gen1Plus = remember { DeviceHardwareUtils.isSnapdragon8Gen1OrHigher() }
    val socName = remember { DeviceHardwareUtils.getSocModelName().ifBlank { "Не определён" } }
    val mode by viewModel.liquidGlassMode.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeader("Liquid Glass")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Эффект Liquid Glass",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isApple) {
                                "Временно не доступно на устройствах Apple"
                            } else if (isSnapdragon8Gen1Plus) {
                                "SoC: $socName (Snapdragon 8 Gen 1+ — авто-режим активен)"
                            } else {
                                "SoC: $socName (по умолчанию выкл., можно включить вручную)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isApple) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUTO" to "Авто", "ON" to "Вкл", "OFF" to "Выкл").forEach { (id, label) ->
                        FilterChip(
                            selected = !isApple && mode == id,
                            enabled = !isApple,
                            onClick = { viewModel.setLiquidGlassMode(id) },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalLlmSettingsCard(viewModel: MeshMainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val llmManager = remember(context) { LocalLlmManager(context.applicationContext) }

    val isEnabled by viewModel.isLocalLlmEnabled.collectAsState()
    val activeModel by viewModel.activeLlmModelFile.collectAsState()
    val contextTokens by viewModel.llmContextTokens.collectAsState()
    val downloadState by llmManager.downloadState.collectAsState()

    var downloadedModels by remember { mutableStateOf(llmManager.getDownloadedModels()) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var customUrl by remember { mutableStateOf("") }
    var customFileName by remember { mutableStateOf("custom-model.gguf") }
    val totalRamMb = remember { DeviceHardwareUtils.getTotalRamMb(context) }

    val ggufPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = llmManager.importLocalModel(uri, "imported_model_${System.currentTimeMillis()}.gguf")
                res.onSuccess { file ->
                    downloadedModels = llmManager.getDownloadedModels()
                    viewModel.setActiveLlmModelFile(file.name)
                    Toast.makeText(context, "Модель импортирована: ${file.name}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Ошибка импорта", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeader("Локальный ИИ (опционально)")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Локальная LLM (GGUF)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Необязательная функция. Включается по желанию для работы ИИ в ДЗ без интернета.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { viewModel.setLocalLlmEnabled(it) }
                    )
                }

                if (isEnabled) {
                    HorizontalDivider()
                    Text(
                        text = "ОЗУ устройства: $totalRamMb МБ • Моделей: ${downloadedModels.size} (${llmManager.getModelsTotalSizeMb()} МБ)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (downloadState.isDownloading) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Загрузка: ${downloadState.downloadedMb} / ${downloadState.totalMb} МБ",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    downloadedModels.forEach { file: File ->
                        val isSelected = activeModel == file.name
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.setActiveLlmModelFile(file.name) }
                                )
                                Column {
                                    Text(file.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("${file.length() / (1024L * 1024L)} МБ", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(onClick = {
                                llmManager.deleteModel(file.name)
                                if (isSelected) viewModel.setActiveLlmModelFile(null)
                                downloadedModels = llmManager.getDownloadedModels()
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Text(
                        text = "Окно контекста: $contextTokens токенов (защита от OOM)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = contextTokens.toFloat(),
                        onValueChange = { viewModel.setLlmContextTokens(it.toInt()) },
                        valueRange = 2048f..4096f,
                        steps = 3
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showCatalogDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = PillShape
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Скачать GGUF")
                        }
                        FilledTonalButton(
                            onClick = { ggufPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = PillShape
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Выбрать файл")
                        }
                    }
                }
            }
        }
    }

    if (showCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            title = { Text("Загрузка GGUF-модели", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    llmManager.modelPresets.forEach { preset ->
                        val compatible = llmManager.isDeviceCompatible(preset)
                        Surface(
                            shape = ExpressiveCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${preset.paramsLabel} • ~${preset.sizeMb} МБ • Мин. ОЗУ ${preset.minRamMb / 1024} ГБ" +
                                            if (!compatible) " (мало ОЗУ)" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (compatible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                    )
                                }
                                TextButton(
                                    enabled = !downloadState.isDownloading,
                                    onClick = {
                                        showCatalogDialog = false
                                        scope.launch {
                                            val res = llmManager.downloadModelFromUrl(
                                                modelId = preset.id,
                                                url = preset.defaultUrl,
                                                targetFileName = preset.fileName
                                            )
                                            res.onSuccess { f ->
                                                downloadedModels = llmManager.getDownloadedModels()
                                                viewModel.setActiveLlmModelFile(f.name)
                                                Toast.makeText(context, "Модель загружена", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Ошибка загрузки", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                ) {
                                    Text("Скачать")
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Text("Или укажите свой URL (.gguf):", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text("Прямая ссылка на .gguf") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = customUrl.isNotBlank() && !downloadState.isDownloading,
                        onClick = {
                            val url = customUrl.trim()
                            showCatalogDialog = false
                            scope.launch {
                                val res = llmManager.downloadModelFromUrl("custom", url, customFileName)
                                res.onSuccess { f ->
                                    downloadedModels = llmManager.getDownloadedModels()
                                    viewModel.setActiveLlmModelFile(f.name)
                                    Toast.makeText(context, "Модель загружена", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Ошибка", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Скачать по ссылке")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCatalogDialog = false }) { Text("Закрыть") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubgroupFilterSettingsCard(viewModel: MeshMainViewModel) {
    val keywords by viewModel.hiddenSubgroupKeywords.collectAsState()
    var newKeyword by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeader("Фильтр подгрупп")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Скрывать уроки чужой подгруппы (например: «2 подгруппа», «группа 2»)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        label = { Text("Метка чужой подгруппы") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            viewModel.addHiddenSubgroupKeyword(newKeyword)
                            newKeyword = ""
                        },
                        shape = PillShape
                    ) {
                        Text("Скрыть")
                    }
                }
                if (keywords.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        keywords.forEach { kw ->
                            InputChip(
                                selected = true,
                                onClick = { viewModel.removeHiddenSubgroupKeyword(kw) },
                                label = { Text(kw) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Удалить", modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClansPrivacySettingsCard(viewModel: MeshMainViewModel) {
    val bgSync by viewModel.clanBackgroundSyncEnabled.collectAsState()
    val wifiOnly by viewModel.clanWifiOnlySync.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeader("Кланы города")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Фоновый E2EE-обмен", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = bgSync, onCheckedChange = { viewModel.setClanBackgroundSyncEnabled(it) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Приоритет Wi-Fi для синхронизации", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = wifiOnly, onCheckedChange = { viewModel.setClanWifiOnlySync(it) })
                }
                FilledTonalButton(
                    onClick = { viewModel.selectTab(MainTab.CLANS) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape
                ) {
                    Text("Открыть кланы и рейтинг")
                }
            }
        }
    }
}

@Composable
private fun ExportSettingsCard(viewModel: MeshMainViewModel) {
    val context = LocalContext.current
    val weekSchedule by viewModel.weekSchedule.collectAsState()
    val homeworkList by viewModel.homeworkList.collectAsState()
    val subjectSummaries by viewModel.subjectSummaries.collectAsState()

    var selectedType by remember { mutableIntStateOf(0) } // 0=Расписание, 1=ДЗ, 2=Оценки
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeader("Экспорт данных")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedType == 0, onClick = { selectedType = 0 }, label = { Text("Расписание") })
                    FilterChip(selected = selectedType == 1, onClick = { selectedType = 1 }, label = { Text("ДЗ") })
                    FilterChip(selected = selectedType == 2, onClick = { selectedType = 2 }, label = { Text("Оценки") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.ext.uppercase()) }
                        )
                    }
                }
                Button(
                    onClick = {
                        val (baseName, content) = when (selectedType) {
                            0 -> "schedule" to ExportManager.formatSchedule("Расписание", weekSchedule, selectedFormat)
                            1 -> "homework" to ExportManager.formatHomework("Домашние задания", homeworkList, selectedFormat)
                            else -> "marks" to ExportManager.formatMarks("Успеваемость", subjectSummaries, selectedFormat)
                        }
                        ExportManager.exportAndShare(context, baseName, content, selectedFormat)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Экспортировать (${selectedFormat.label})")
                }
            }
        }
    }
}
