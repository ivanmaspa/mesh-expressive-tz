package ru.mesh.expressive.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.clan.ClanCryptoManager
import ru.mesh.expressive.data.clan.ClanRelayManager
import ru.mesh.expressive.data.model.ClanInfo
import ru.mesh.expressive.data.model.ClanLeaderboardEntry
import ru.mesh.expressive.data.model.SubjectCurriculumCatalog
import ru.mesh.expressive.ui.components.ClanIcon
import ru.mesh.expressive.ui.components.ExpressiveIconButton
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.ExpressiveHeroShape
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClansScreen(
    viewModel: MeshMainViewModel,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val profile by viewModel.studentProfile.collectAsState()
    val currentClan by viewModel.currentClan.collectAsState()
    val weekSchedule by viewModel.weekSchedule.collectAsState()
    val subjectSummaries by viewModel.subjectSummaries.collectAsState()
    val shareConsent by viewModel.clanShareMetricsConsent.collectAsState()

    val relayManager = remember(context) { ClanRelayManager(context.applicationContext) }

    // Динамический список предметов по классу пользователя + расписанию + оценкам
    val availableSubjects = remember(profile.className, weekSchedule, subjectSummaries) {
        val schedSubjects = weekSchedule.values.flatten().map { it.subject }
        val markSubjects = subjectSummaries.map { it.subject }
        SubjectCurriculumCatalog.buildSubjectsForStudent(
            className = profile.className,
            scheduleSubjects = schedSubjects,
            marksSubjects = markSubjects
        )
    }

    var selectedSubject by remember { mutableStateOf("Все предметы") }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var sortByMarksCount by remember { mutableStateOf(false) } // false = По среднему баллу, true = По количеству оценок
    var useWeightedAvg by remember { mutableStateOf(true) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showInviteQrDialog by remember { mutableStateOf(false) }

    val myClanEntry = remember(currentClan) {
        currentClan?.let { relayManager.buildClanLeaderboardEntry(it) }
    }

    val leaderboard = remember(myClanEntry, sortByMarksCount, useWeightedAvg, selectedSubject) {
        val entries = listOfNotNull(myClanEntry)
        if (sortByMarksCount) {
            entries.sortedByDescending { it.getMarksCountForSubject(selectedSubject) }
        } else {
            entries.sortedByDescending { it.getAvgForSubject(selectedSubject, useWeightedAvg) }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClanIcon(size = 24.dp, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Кланы города",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    ExpressiveIconButton(tooltipText = "Назад", onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (currentClan != null) {
                        ExpressiveIconButton(
                            tooltipText = "Синхронизировать (E2EE)",
                            onClick = {
                                viewModel.syncClanNow(context)
                                Toast.makeText(context, "Дельта-пакет отправлен через E2EE", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Синхронизировать")
                        }
                    }
                    // Кнопка с тремя точками для выбора предмета (ТЗ п. 5.2)
                    Box {
                        ExpressiveIconButton(
                            tooltipText = "Фильтр по предметам",
                            onClick = { subjectMenuExpanded = true }
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Выбор предмета")
                        }
                        DropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false }
                        ) {
                            availableSubjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = subj,
                                            fontWeight = if (subj == selectedSubject) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (subj == selectedSubject) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null,
                                    onClick = {
                                        selectedSubject = subj
                                        subjectMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)
        ) {
            // 1. Карточка моего клана (или приглашение создать / вступить)
            item {
                val clan = currentClan
                if (clan == null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ExpressiveHeroShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ClanIcon(size = 28.dp, tint = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = "Децентрализованные кланы",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "До 5 участников • E2EE без сервера • Без передачи ФИО и оценок",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = PillShape
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Создать клан")
                                }
                                FilledTonalButton(
                                    onClick = { showJoinDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = PillShape
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Вступить")
                                }
                            }
                        }
                    }
                } else {
                    MyClanManagementCard(
                        clan = clan,
                        shareConsent = shareConsent,
                        onToggleConsent = {
                            viewModel.setClanShareMetricsConsent(it)
                            viewModel.syncClanNow(context)
                        },
                        onShowInvite = { showInviteQrDialog = true },
                        onKickMember = { memberId -> viewModel.kickClanMember(memberId, context) },
                        onLeaveClan = { viewModel.leaveClan(context) }
                    )
                }
            }

            // 2. Панель настроек рейтинга (раздельные вкладки + переключатель простого/взвешенного + выбранный предмет)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Рейтинг кланов",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .clickable { subjectMenuExpanded = true }
                            ) {
                                Text(
                                    text = selectedSubject,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Раздельные вкладки сортировки (ТЗ п. 5.1, 5.3)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !sortByMarksCount,
                                onClick = { sortByMarksCount = false },
                                label = { Text("По среднему баллу") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = sortByMarksCount,
                                onClick = { sortByMarksCount = true },
                                label = { Text("По кол-ву оценок") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!sortByMarksCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (useWeightedAvg) "Средневзвешенный балл (с весами API)" else "Простой средний балл",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = useWeightedAvg,
                                    onCheckedChange = { useWeightedAvg = it }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Таблица рейтинга кланов
            if (leaderboard.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ExpressiveCardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ClanIcon(size = 40.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Пока нет подтверждённых кланов",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Создайте клан или вступите по invite-ссылке/QR-коду. Только подтверждённые E2EE-данные участвуют в рейтинге.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(leaderboard, key = { _, e -> e.clanId }) { index, entry ->
                    ClanLeaderboardCard(
                        rank = index + 1,
                        entry = entry,
                        selectedSubject = selectedSubject,
                        useWeighted = useWeightedAvg,
                        highlightMarksCount = sortByMarksCount
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        var clanName by remember { mutableStateOf("") }
        var cityName by remember { mutableStateOf("Москва") }
        var aliasName by remember { mutableStateOf("Игрок 1") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Создать клан (до 5 чел.)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = clanName,
                        onValueChange = { clanName = it },
                        label = { Text("Название клана") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cityName,
                        onValueChange = { cityName = it },
                        label = { Text("Город") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aliasName,
                        onValueChange = { aliasName = it },
                        label = { Text("Ваш псевдоним (без ФИО)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createClan(clanName, cityName, aliasName, context)
                    showCreateDialog = false
                }) {
                    Text("Создать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showJoinDialog) {
        var inviteInput by remember { mutableStateOf("") }
        var aliasName by remember { mutableStateOf("Участник") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Вступить в клан") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Вставьте криптографическую invite-ссылку (mesh-clan://...), полученную от владельца клана.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = inviteInput,
                        onValueChange = { inviteInput = it },
                        label = { Text("Invite-ссылка") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aliasName,
                        onValueChange = { aliasName = it },
                        label = { Text("Ваш псевдоним (без ФИО)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ok = viewModel.joinClanByInvite(inviteInput, aliasName, context)
                    if (ok) {
                        showJoinDialog = false
                        Toast.makeText(context, "Вы вступили в клан", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Некорректная invite-ссылка", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Вступить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showInviteQrDialog && currentClan != null) {
        val clan = currentClan!!
        val inviteLink = remember(clan) {
            ClanCryptoManager.buildInviteDeepLink(
                clanId = clan.clanId,
                name = clan.name,
                city = clan.city,
                secretBase64 = clan.sharedSecretBase64,
                ownerMemberId = clan.ownerMemberId,
                publicKeyHex = clan.publicKeyHex
            )
        }
        AlertDialog(
            onDismissRequest = { showInviteQrDialog = false },
            title = { Text("Приглашение в клан") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DeterministicQrBadge(payload = inviteLink, modifier = Modifier.size(168.dp))
                    Text(
                        text = "Максимум ${ClanInfo.MAX_MEMBERS} участников. Ключ передаётся напрямую без сервера.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Invite", inviteLink))
                            Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Копировать")
                        }
                        Button(onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Присоединяйся к нашему клану «${clan.name}»: $inviteLink")
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Отправить приглашение"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Отправить")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInviteQrDialog = false }) { Text("Закрыть") }
            }
        )
    }
}

@Composable
private fun MyClanManagementCard(
    clan: ClanInfo,
    shareConsent: Boolean,
    onToggleConsent: (Boolean) -> Unit,
    onShowInvite: () -> Unit,
    onKickMember: (String) -> Unit,
    onLeaveClan: () -> Unit
) {
    val isOwner = clan.myMemberId == clan.ownerMemberId
    val lastSyncLabel = remember(clan.lastSyncAt) {
        if (clan.lastSyncAt <= 0L) "Только что"
        else SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(clan.lastSyncAt))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveHeroShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClanIcon(size = 28.dp, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = clan.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${clan.city} • ${clan.members.size}/${ClanInfo.MAX_MEMBERS} уч. • Обновлено: $lastSyncLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isOwner && clan.members.size < ClanInfo.MAX_MEMBERS) {
                    FilledTonalIconButton(onClick = onShowInvite) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = "Пригласить")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Передавать мои агрегированные показатели (E2EE)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = shareConsent, onCheckedChange = onToggleConsent)
            }

            HorizontalDivider()

            clan.members.forEach { member ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = member.alias + if (member.memberId == clan.myMemberId) " (вы)" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (member.isOwner) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Владелец",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = if (member.shareMetricsConsent) {
                                "Ср. балл: ${"%.2f".format(member.simpleAvg)} • Оценок: ${member.marksCount}"
                            } else {
                                "Показатели скрыты участником"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isOwner && member.memberId != clan.myMemberId) {
                        IconButton(onClick = { onKickMember(member.memberId) }) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = "Исключить", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onLeaveClan,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Покинуть клан")
                }
            }
        }
    }
}

@Composable
private fun ClanLeaderboardCard(
    rank: Int,
    entry: ClanLeaderboardEntry,
    selectedSubject: String,
    useWeighted: Boolean,
    highlightMarksCount: Boolean
) {
    val isTop3 = rank in 1..3
    val containerColor = when (rank) {
        1 -> MaterialTheme.colorScheme.primaryContainer
        2 -> MaterialTheme.colorScheme.secondaryContainer
        3 -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val avg = entry.getAvgForSubject(selectedSubject, useWeighted)
    val count = entry.getMarksCountForSubject(selectedSubject)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isTop3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isTop3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            ClanIcon(size = 24.dp, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name + if (entry.isMyClan) " (Ваш клан)" else "",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.memberCount} уч. • Оценок: $count" + if (entry.isStale) " • Устаревшие данные" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (highlightMarksCount) "$count" else "%.2f".format(avg),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (highlightMarksCount) "оценок" else if (useWeighted) "взвеш." else "простой",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Детерминированная визуальная матрица приглашения (QR-образный идентификатор ключа клана).
 */
@Composable
private fun DeterministicQrBadge(payload: String, modifier: Modifier = Modifier) {
    val hash = remember(payload) { ClanCryptoManager.sha256Hex(payload) }
    val fg = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surface
    Canvas(modifier = modifier.clip(ExpressiveCardShape).background(bg).padding(12.dp)) {
        val gridSize = 11
        val cell = size.width / gridSize
        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val isFinder = (x < 3 && y < 3) || (x >= gridSize - 3 && y < 3) || (x < 3 && y >= gridSize - 3)
                val bitIndex = (y * gridSize + x) % hash.length
                val nibble = hash[bitIndex].digitToIntOrNull(16) ?: 0
                val filled = isFinder || (nibble % 2 == 0)
                if (filled) {
                    drawRect(
                        color = fg,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell * 0.92f, cell * 0.92f)
                    )
                }
            }
        }
    }
}
