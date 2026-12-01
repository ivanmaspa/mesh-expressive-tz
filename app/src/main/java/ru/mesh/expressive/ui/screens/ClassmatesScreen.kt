package ru.mesh.expressive.ui.screens

import ru.mesh.expressive.ui.components.ExpressiveIconButton

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import ru.mesh.expressive.ui.components.expressiveBounceClick
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.ClassmateItem
import ru.mesh.expressive.ui.components.ExpressiveEmptyState
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassmatesScreen(viewModel: MeshMainViewModel) {
    val classmates by viewModel.classmates.collectAsState()
    val isClassmatesLoading by viewModel.isClassmatesLoading.collectAsState()
    val profile by viewModel.studentProfile.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedClassmateForModal by remember { mutableStateOf<ClassmateItem?>(null) }
    var showCopyPreviewDialog by remember { mutableStateOf(false) }

    val filteredList = remember(classmates, searchQuery) {
        if (searchQuery.isBlank()) {
            classmates
        } else {
            classmates.filter {
                "${it.firstName} ${it.lastName}".contains(searchQuery, ignoreCase = true) ||
                it.gamificationId.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val birthdayClassmates = remember(classmates) {
        classmates.filter { it.isBirthdayToday }
    }

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshData() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
        ) {
            // 1. Class Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveHeroShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(M3Cookie7Shape(7))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = "Класс ${profile.className}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = profile.schoolName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "${classmates.size} уч.",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        if (classmates.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { showCopyPreviewDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = PillShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Скопировать список класса (А-Я)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // 2. Birthday Notification if any
            if (birthdayClassmates.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ExpressiveCardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cake,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Сегодня день рождения!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = birthdayClassmates.joinToString { "${it.firstName} ${it.lastName}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск одноклассника...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            ExpressiveIconButton(tooltipText = "Очистить", onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape,
                    singleLine = true
                )
            }

            // 4. Classmates List
            if (filteredList.isEmpty()) {
                item {
                    val subtitleText = when {
                        searchQuery.isNotEmpty() -> "Никого не найдено по запросу '$searchQuery'"
                        isClassmatesLoading || isRefreshing -> "Список одноклассников загружается..."
                        else -> "Список одноклассников недоступен (сервис рейтинга класса отключён в регионе или школе)"
                    }
                    ExpressiveEmptyState(
                        title = if (isClassmatesLoading || isRefreshing) "Загрузка..." else "Здесь ничего нет",
                        subtitle = subtitleText,
                        icon = Icons.Rounded.PeopleOutline
                    )
                }
            } else {
                items(filteredList, key = { it.profileId }) { classmate ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ExpressiveCardShape)
                            .clickable { selectedClassmateForModal = classmate },
                        shape = ExpressiveCardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (classmate.isCurrentUser)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (classmate.isCurrentUser) "${classmate.firstName} ${classmate.lastName} (Вы)" else "${classmate.firstName} ${classmate.lastName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (classmate.isCurrentUser) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (classmate.isCurrentUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (classmate.isBirthdayToday) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Cake,
                                                contentDescription = null,
                                                tint = StarGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "ID: ${classmate.gamificationId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (classmate.isCurrentUser) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (classmate.isCurrentUser) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedClassmateForModal != null) {
        ClassmateDetailBottomSheet(
            classmate = selectedClassmateForModal!!,
            onDismiss = { selectedClassmateForModal = null }
        )
    }

    if (showCopyPreviewDialog) {
        val context = LocalContext.current
        val sortedList = remember(classmates) {
            classmates.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { "${it.lastName} ${it.firstName}".trim() }
            )
        }
        var copyFormat by remember { mutableIntStateOf(1) } // 0 = Обычный, 1 = Нумерованный, 2 = Через запятую
        val excludedIndices = remember { mutableStateMapOf<Int, Boolean>() }

        val selectedNames = sortedList.mapIndexedNotNull { idx, cm ->
            if (excludedIndices[idx] == true) null else "${cm.lastName} ${cm.firstName}".trim()
        }
        val previewText = remember(selectedNames, copyFormat, profile.className) {
            when (copyFormat) {
                0 -> selectedNames.joinToString("\n")
                2 -> selectedNames.joinToString(", ")
                else -> buildString {
                    appendLine("Список класса ${profile.className} (${selectedNames.size} уч.):")
                    selectedNames.forEachIndexed { idx, name ->
                        appendLine("${idx + 1}. $name")
                    }
                }.trim()
            }
        }

        AlertDialog(
            onDismissRequest = { showCopyPreviewDialog = false },
            title = { Text("Копировать список класса", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Формат копирования:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = copyFormat == 0, onClick = { copyFormat = 0 }, label = { Text("Обычный") })
                        FilterChip(selected = copyFormat == 1, onClick = { copyFormat = 1 }, label = { Text("Нумер.") })
                        FilterChip(selected = copyFormat == 2, onClick = { copyFormat = 2 }, label = { Text("В строку") })
                    }
                    Text(
                        text = "Исключите отдельные записи при необходимости (защита ПДн):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sortedList.forEachIndexed { idx, cm ->
                        val fullName = "${cm.lastName} ${cm.firstName}".trim()
                        val included = excludedIndices[idx] != true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { excludedIndices[idx] = included },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = included,
                                onCheckedChange = { excludedIndices[idx] = !it }
                            )
                            Text(text = fullName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedNames.isNotEmpty(),
                    onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Список класса", previewText))
                        Toast.makeText(context, "Скопировано (${selectedNames.size} уч.)", Toast.LENGTH_SHORT).show()
                        showCopyPreviewDialog = false
                    }
                ) {
                    Text("Копировать (${selectedNames.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCopyPreviewDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassmateDetailBottomSheet(
    classmate: ClassmateItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        windowInsets = WindowInsets(0, 0, 0, 0),
        shape = ExpressiveBottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = if (classmate.isCurrentUser) M3Cookie7Shape(points = 8) else CircleShape,
                    color = if (classmate.isCurrentUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (classmate.isCurrentUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = "${classmate.firstName} ${classmate.lastName}${if (classmate.isCurrentUser) " (Вы)" else ""}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Идентификаторы профиля",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(10.dp))

            val idSegCount = if (classmate.profileId > 0) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // 1. Person ID (GUID)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = expressiveSheetSegmentShape(0, idSegCount),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Person ID (GUID)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = classmate.contingentGuid.ifBlank { "Не указан" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (classmate.contingentGuid.isNotBlank()) {
                        ExpressiveIconButton(tooltipText = "Копировать Person ID", onClick = {
                                clipboardManager.setText(AnnotatedString(classmate.contingentGuid))
                                Toast.makeText(context, "Person ID скопирован", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Копировать Person ID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 2. Gamification ID
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = expressiveSheetSegmentShape(1, idSegCount),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gamification ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = classmate.gamificationId.ifBlank { "Не указан" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (classmate.gamificationId.isNotBlank()) {
                        ExpressiveIconButton(tooltipText = "Копировать Gamification ID", onClick = {
                                clipboardManager.setText(AnnotatedString(classmate.gamificationId))
                                Toast.makeText(context, "Gamification ID скопирован", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Копировать Gamification ID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (classmate.profileId > 0) {
                // 3. Profile ID
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = expressiveSheetSegmentShape(2, idSegCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Profile ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${classmate.profileId}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        ExpressiveIconButton(tooltipText = "Копировать Profile ID", onClick = {
                                clipboardManager.setText(AnnotatedString("${classmate.profileId}"))
                                Toast.makeText(context, "Profile ID скопирован", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Копировать Profile ID",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
