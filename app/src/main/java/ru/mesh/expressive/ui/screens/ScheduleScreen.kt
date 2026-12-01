package ru.mesh.expressive.ui.screens

import ru.mesh.expressive.ui.components.ExpressiveIconButton

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.AttendanceType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.components.searchHighlight
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

@Composable
fun ScheduleScreen(viewModel: MeshMainViewModel) {
    val haptic = LocalHapticFeedback.current
    val weekSchedule by viewModel.weekSchedule.collectAsState()
    val scheduleToday by viewModel.scheduleToday.collectAsState()
    val scheduleTomorrow by viewModel.scheduleTomorrow.collectAsState()
    val isCompactSchedule by viewModel.isCompactSchedule.collectAsState()
    val hideExtraActivities by viewModel.hideExtraActivities.collectAsState()
    val hiddenSubgroupKeywords by viewModel.hiddenSubgroupKeywords.collectAsState()
    val scheduleChanges by viewModel.scheduleChanges.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    data class DaySelectorItem(
        val dayIndex: Int,
        val dayName: String,
        val dayNumber: String,
        val dateStr: String,
        val isToday: Boolean
    )

    val sdf = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()) }
    val todayCal = java.util.Calendar.getInstance()
    val todayDow = todayCal.get(java.util.Calendar.DAY_OF_WEEK)
    val todayDateStr = remember { sdf.format(todayCal.time) }

    val isSunday = todayDow == java.util.Calendar.SUNDAY
    val isNextWeekAuto = remember(isSunday, weekSchedule) {
        if (isSunday) {
            true
        } else if (todayDow == java.util.Calendar.SATURDAY) {
            val saturdayLessons = weekSchedule[todayDateStr]
            saturdayLessons.isNullOrEmpty()
        } else {
            false
        }
    }

    var weekOffset by rememberSaveable { mutableIntStateOf(if (isNextWeekAuto) 1 else 0) }

    val weekDays = remember(weekOffset) {
        val cal = java.util.Calendar.getInstance()
        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
        // Точный математический сдвиг до понедельника текущей недели
        val daysSinceMonday = if (dow == java.util.Calendar.SUNDAY) 6 else dow - java.util.Calendar.MONDAY
        cal.add(java.util.Calendar.DAY_OF_MONTH, -daysSinceMonday)
        if (weekOffset != 0) {
            cal.add(java.util.Calendar.DAY_OF_MONTH, weekOffset * 7)
        }
        val dayNames = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")
        val curDateStr = sdf.format(java.util.Calendar.getInstance().time)

        (0 until 6).map { i ->
            val dateStr = sdf.format(cal.time)
            val dayNum = cal.get(java.util.Calendar.DAY_OF_MONTH).toString()
            val item = DaySelectorItem(
                dayIndex = i,
                dayName = dayNames[i],
                dayNumber = dayNum,
                dateStr = dateStr,
                isToday = dateStr == curDateStr
            )
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
            item
        }
    }

    // Автоматическая подгрузка расписания уроков для выбранной недели, если данных еще нет в кэше
    LaunchedEffect(weekOffset) {
        val firstDate = weekDays.firstOrNull()?.dateStr ?: return@LaunchedEffect
        val lastDate = weekDays.lastOrNull()?.dateStr ?: return@LaunchedEffect
        val isAlreadyCached = weekDays.all { weekSchedule.containsKey(it.dateStr) }
        if (!isAlreadyCached) {
            viewModel.loadScheduleForDates(firstDate, lastDate)
        }
    }

    val currentMonthYear = remember(weekDays) {
        val firstDateStr = weekDays.firstOrNull()?.dateStr ?: ""
        val parsed = try { sdf.parse(firstDateStr) } catch (_: Exception) { null }
        if (parsed != null) {
            val month = java.text.SimpleDateFormat("LLLL", java.util.Locale("ru")).format(parsed)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale("ru")) else it.toString() }
            val year = java.text.SimpleDateFormat("yyyy", java.util.Locale.getDefault()).format(parsed)
            "$month $year"
        } else {
            val cal = java.util.Calendar.getInstance()
            val month = java.text.SimpleDateFormat("LLLL", java.util.Locale("ru")).format(cal.time)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale("ru")) else it.toString() }
            val year = cal.get(java.util.Calendar.YEAR)
            "$month $year"
        }
    }

    val hideEmptyScheduleDays by viewModel.hideEmptyScheduleDays.collectAsState()

    val displayedWeekDays = remember(weekDays, weekSchedule, hideEmptyScheduleDays, hideExtraActivities) {
        if (!hideEmptyScheduleDays) weekDays
        else {
            weekDays.filter { day ->
                val dayLessons = weekSchedule[day.dateStr].orEmpty()
                val visibleLessons = if (hideExtraActivities) dayLessons.filterNot { it.isExtraActivity } else dayLessons
                day.isToday || visibleLessons.isNotEmpty()
            }.ifEmpty { weekDays }
        }
    }

    val daysDates = remember(weekDays) {
        weekDays.map { it.dateStr }
    }

    val todayDayOfWeekIndex = remember {
        val cal = java.util.Calendar.getInstance()
        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
        when (dow) {
            java.util.Calendar.MONDAY -> 0
            java.util.Calendar.TUESDAY -> 1
            java.util.Calendar.WEDNESDAY -> 2
            java.util.Calendar.THURSDAY -> 3
            java.util.Calendar.FRIDAY -> 4
            java.util.Calendar.SATURDAY -> 5
            else -> 0
        }
    }

    val defaultSelectedDayIndex = remember(weekOffset, scheduleToday, isSunday) {
        if (isSunday) {
            0 // В воскресенье всегда выбираем понедельник
        } else if (weekOffset == 0) {
            val isTomorrow = viewModel.computeSmartDefaultDay(scheduleToday) == ru.mesh.expressive.ui.viewmodel.DashboardDay.TOMORROW
            if (isTomorrow && todayDayOfWeekIndex < 5) {
                todayDayOfWeekIndex + 1
            } else {
                todayDayOfWeekIndex
            }
        } else {
            0
        }
    }

    var selectedDayIndex by rememberSaveable { mutableIntStateOf(defaultSelectedDayIndex) }
    var userManuallySelectedDay by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(defaultSelectedDayIndex) {
        if (!userManuallySelectedDay) {
            selectedDayIndex = defaultSelectedDayIndex
        }
    }

    LaunchedEffect(displayedWeekDays) {
        if (displayedWeekDays.isNotEmpty() && displayedWeekDays.none { it.dayIndex == selectedDayIndex }) {
            selectedDayIndex = displayedWeekDays.first().dayIndex
        }
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val pendingScheduleSubjectScroll by viewModel.pendingScheduleSubjectScroll.collectAsState()
    var highlightedLessonSubject by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingScheduleSubjectScroll, scheduleToday, scheduleTomorrow, selectedDayIndex) {
        val targetSubj = pendingScheduleSubjectScroll ?: return@LaunchedEffect
        val inToday = scheduleToday.indexOfFirst { it.subject.equals(targetSubj, ignoreCase = true) }
        val inTomorrow = scheduleTomorrow.indexOfFirst { it.subject.equals(targetSubj, ignoreCase = true) }
        if (inToday >= 0 && selectedDayIndex != todayDayOfWeekIndex) {
            userManuallySelectedDay = true
            weekOffset = 0
            selectedDayIndex = todayDayOfWeekIndex
            return@LaunchedEffect
        } else if (inToday < 0 && inTomorrow >= 0 && selectedDayIndex != (todayDayOfWeekIndex + 1).coerceAtMost(5)) {
            userManuallySelectedDay = true
            weekOffset = 0
            selectedDayIndex = (todayDayOfWeekIndex + 1).coerceAtMost(5)
            return@LaunchedEffect
        }
        val idx = when {
            inToday >= 0 && selectedDayIndex == todayDayOfWeekIndex -> inToday
            inTomorrow >= 0 -> inTomorrow
            else -> -1
        }
        if (idx >= 0) {
            highlightedLessonSubject = targetSubj
            listState.animateScrollToItem(1 + idx)
        }
        viewModel.clearPendingScheduleSubjectScroll()
    }

    LaunchedEffect(highlightedLessonSubject) {
        if (highlightedLessonSubject != null) {
            kotlinx.coroutines.delay(1600)
            highlightedLessonSubject = null
        }
    }

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshData() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)
        ) {
            // Compact Weekly Calendar Strip (Chips)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        // Month, Week Navigation & Quick Today Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentMonthYear,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.width(4.dp))
                                ExpressiveIconButton(tooltipText = "Предыдущая неделя", onClick = {
                                        weekOffset--
                                        userManuallySelectedDay = true
                                        selectedDayIndex = 0
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Предыдущая неделя",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExpressiveIconButton(tooltipText = "Следующая неделя", onClick = {
                                        weekOffset++
                                        userManuallySelectedDay = true
                                        selectedDayIndex = 0
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Следующая неделя",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val isCurrentActiveWeek = weekOffset == (if (isNextWeekAuto) 1 else 0)
                                val isCurrentActiveDay = if (isSunday) selectedDayIndex == 0 else selectedDayIndex == todayDayOfWeekIndex
                                if (!isCurrentActiveWeek || !isCurrentActiveDay) {
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .clip(PillShape)
                                            .expressiveBounceClick {
                                                weekOffset = if (isNextWeekAuto) 1 else 0
                                                userManuallySelectedDay = false
                                                selectedDayIndex = defaultSelectedDayIndex
                                            }
                                    ) {
                                        Text(
                                            text = if (isSunday) "К след. ПН" else if (!isCurrentActiveWeek) "К текущей" else "Сегодня",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                // Компактная кнопка рейтинга кланов (ТЗ п. 3.1, 3.2)
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .expressiveBounceClick {
                                            viewModel.selectTab(ru.mesh.expressive.ui.viewmodel.MainTab.CLANS)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        ru.mesh.expressive.ui.components.ClanIcon(
                                            size = 18.dp,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Material 3 Connected Button Group for Weekdays (Пн–Сб)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            displayedWeekDays.forEachIndexed { index, day ->
                                val isSelected = day.dayIndex == selectedDayIndex
                                val isFirst = index == 0
                                val isLast = index == displayedWeekDays.size - 1
                                val isToday = day.isToday
                                val isDark = isSystemInDarkTheme()

                                val shape: Shape = when {
                                    displayedWeekDays.size == 1 -> RoundedCornerShape(percent = 50)
                                    isFirst -> RoundedCornerShape(
                                        topStart = CornerSize(50),
                                        bottomStart = CornerSize(50),
                                        topEnd = CornerSize(8.dp),
                                        bottomEnd = CornerSize(8.dp)
                                    )
                                    isLast -> RoundedCornerShape(
                                        topStart = CornerSize(8.dp),
                                        bottomStart = CornerSize(8.dp),
                                        topEnd = CornerSize(50),
                                        bottomEnd = CornerSize(50)
                                    )
                                    else -> RoundedCornerShape(8.dp)
                                }

                                val chipBgColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> if (isDark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                                        else -> if (isDark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 700f),
                                    label = "chipBg"
                                )

                                val dayNameColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        isToday -> if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    label = "dayNameColor"
                                )

                                val dayNumColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    label = "dayNumColor"
                                )

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(shape)
                                        .clickable {
                                            if (!isSelected) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                userManuallySelectedDay = true
                                                selectedDayIndex = day.dayIndex
                                            }
                                        },
                                    shape = shape,
                                    color = chipBgColor,
                                    border = null
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (isToday && !isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                            }
                                            Text(
                                                text = day.dayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = dayNameColor
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = day.dayNumber,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = dayNumColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Lessons List for Selected Day
            val selectedDateStr = daysDates.getOrNull(selectedDayIndex) ?: ""
            val rawLessons = weekSchedule[selectedDateStr]
                ?: if (weekOffset == 0 && !isSunday) {
                    when (selectedDayIndex) {
                        todayDayOfWeekIndex -> scheduleToday
                        todayDayOfWeekIndex + 1 -> scheduleTomorrow
                        else -> emptyList()
                    }
                } else {
                    emptyList()
                }
            val baseLessons = if (hideExtraActivities) rawLessons.filterNot { it.isExtraActivity } else rawLessons
            val lessons = if (hiddenSubgroupKeywords.isEmpty()) {
                baseLessons
            } else {
                baseLessons.filterNot { lesson ->
                    val haystack = "${lesson.subject} ${lesson.room} ${lesson.topic} ${lesson.lessonFormName.orEmpty()}".lowercase()
                    hiddenSubgroupKeywords.any { kw -> kw.isNotBlank() && haystack.contains(kw.lowercase()) }
                }
            }

            // Индикатор оставшегося времени активного урока / перемены (ТЗ п. 3)
            if (selectedDay?.isToday == true && lessons.isNotEmpty()) {
                val liveTimerText = computeActiveLessonTimerText(lessons)
                if (liveTimerText != null) {
                    item(key = "live_lesson_timer") {
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = liveTimerText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (lessons.isEmpty()) {
                item(key = "schedule_empty_$selectedDayIndex") {
                    ru.mesh.expressive.ui.components.ExpressiveEmptyState(
                        title = "Здесь ничего нет",
                        subtitle = "На выбранный день уроков в расписании нет",
                        icon = Icons.Rounded.CalendarToday
                    )
                }
            } else {
                itemsIndexed(
                    items = lessons,
                    key = { index, it -> "${index}_${it.id.ifBlank { "${selectedDayIndex}_${it.lessonNumber}_${it.startTime}_${it.subject}" }}" },
                    contentType = { _, _ -> "lesson" }
                ) { _, lesson ->
                    val changeKey = "${selectedDateStr}_${lesson.lessonNumber}_${lesson.startTime}"
                    val lessonChange = scheduleChanges[changeKey]
                    DetailedLessonCard(
                        lesson = lesson,
                        isCompact = isCompactSchedule,
                        isHighlighted = highlightedLessonSubject?.equals(lesson.subject, ignoreCase = true) == true,
                        lessonChange = lessonChange,
                        onClick = { viewModel.openLessonDetails(lesson) }
                    )
                }
            }

            // Каникулы и график периодов внизу расписания
            item(key = "vacations_card") {
                Spacer(modifier = Modifier.height(6.dp))
                ru.mesh.expressive.ui.components.VacationsCard(
                    viewModel = viewModel,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun DetailedLessonCard(
    lesson: LessonScheduleItem,
    isCompact: Boolean = false,
    isHighlighted: Boolean = false,
    lessonChange: ru.mesh.expressive.ui.viewmodel.ScheduleLessonChange? = null,
    onClick: (() -> Unit)? = null
) {
    val isControlWork = lesson.isControlWork ||
        lesson.lessonFormName?.contains("Контрольн", ignoreCase = true) == true
    if (isCompact) {
        val compactShape = RoundedCornerShape(14.dp)
        val compactColor = if (lesson.isOngoing)
            MaterialTheme.colorScheme.primaryContainer
        else
            MaterialTheme.colorScheme.surfaceContainerLow
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .searchHighlight(isHighlighted, cornerRadius = 14.dp)
                .clip(compactShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            shape = compactShape,
            colors = CardDefaults.cardColors(
                containerColor = if (lesson.isOngoing)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (lesson.isOngoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${lesson.lessonNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lesson.isOngoing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${lesson.startTime}–${lesson.endTime}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (lesson.room.isNotBlank() && lesson.room != "—") {
                            Text(
                                text = " • ${lesson.room}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lesson.subject,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isControlWork) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "КР",
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LessonAttendanceBadge(status = lesson.attendanceStatus, compact = true)
                        val hasMark = lesson.mark != null || lesson.isPoint || !lesson.rawMark.isNullOrBlank()
                        if (hasMark) {
                            val isPt = lesson.isPoint || lesson.rawMark?.endsWith(".") == true || lesson.rawMark == "."
                            val markText = when {
                                !lesson.rawMark.isNullOrBlank() -> lesson.rawMark!!
                                isPt -> if (lesson.mark != null) "${lesson.mark}." else "•"
                                lesson.mark != null -> "${lesson.mark}"
                                else -> "•"
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isPt) ScoreOrangeContainer else MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = markText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPt) ScoreOrange else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                if (!lesson.homework.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ru.mesh.expressive.ui.components.LinkifiedText(
                        text = "ДЗ: ${lesson.homework}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        // Standard detailed view: room moved to time line, teacher removed
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .searchHighlight(isHighlighted, cornerRadius = 20.dp)
                .clip(ExpressiveCardShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(
                containerColor = if (lesson.isOngoing)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (lesson.isOngoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${lesson.lessonNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lesson.isOngoing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val timeAndRoom = buildString {
                            append("${lesson.startTime} – ${lesson.endTime}")
                            if (lesson.room.isNotBlank() && lesson.room != "—") {
                                append(" • ${lesson.room}")
                            }
                        }
                        Text(
                            text = timeAndRoom,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LessonAttendanceBadge(status = lesson.attendanceStatus, compact = false)
                        val hasDetailedMark = lesson.mark != null || lesson.isPoint || !lesson.rawMark.isNullOrBlank()
                        if (hasDetailedMark) {
                            val isPt = lesson.isPoint || lesson.rawMark?.endsWith(".") == true || lesson.rawMark == "."
                            val markText = when {
                                !lesson.rawMark.isNullOrBlank() -> lesson.rawMark!!
                                isPt -> if (lesson.mark != null) "${lesson.mark}." else "•"
                                lesson.mark != null -> "${lesson.mark}"
                                else -> "•"
                            }
                            val prefix = if (isPt) "Точка: " else "Оценка: "
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPt) ScoreOrangeContainer else MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "$prefix$markText${if (lesson.markWeight > 1.0) " (вес ${lesson.markWeight.toInt()})" else ""}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPt) ScoreOrange else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (lessonChange?.oldSubject != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lessonChange.oldSubject,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isControlWork) {
                        val badgeText = lesson.lessonFormName?.takeIf { it.isNotBlank() } ?: "КР"
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (lessonChange != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Замена",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                    if (lesson.isOngoing) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "ИДЕТ СЕЙЧАС",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                if (!lesson.homework.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ДЗ: ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ru.mesh.expressive.ui.components.LinkifiedText(
                                text = lesson.homework,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonAttendanceBadge(
    status: ru.mesh.expressive.data.model.AttendanceType,
    compact: Boolean = false
) {
    if (status == ru.mesh.expressive.data.model.AttendanceType.PRESENT) return
    val (label, bg, fg) = when (status) {
        ru.mesh.expressive.data.model.AttendanceType.ABSENT_UNEXCUSED -> Triple(
            "Н",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        ru.mesh.expressive.data.model.AttendanceType.ABSENT_ILLNESS,
        ru.mesh.expressive.data.model.AttendanceType.ABSENT_EXCUSED -> Triple(
            "Н",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        ru.mesh.expressive.data.model.AttendanceType.LATE -> Triple(
            if (compact) "Оп." else "Опоздание",
            ScoreOrangeContainer,
            ScoreOrange
        )
        ru.mesh.expressive.data.model.AttendanceType.PRESENT -> return
    }
    Surface(
        shape = RoundedCornerShape(if (compact) 8.dp else 10.dp),
        color = bg
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 9.dp,
                vertical = if (compact) 2.dp else 4.dp
            ),
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
private fun ScheduleAbsencePreviewContent() {
    val lessons = listOf(
        LessonScheduleItem(
            id = "l1",
            subject = "Алгебра",
            lessonNumber = 1,
            startTime = "08:30",
            endTime = "09:15",
            room = "Каб. 305",
            attendanceStatus = ru.mesh.expressive.data.model.AttendanceType.ABSENT_UNEXCUSED,
            homework = "Параграф 12, № 12.1–12.5"
        ),
        LessonScheduleItem(
            id = "l2",
            subject = "Физика",
            lessonNumber = 2,
            startTime = "09:25",
            endTime = "10:10",
            room = "Каб. 402",
            attendanceStatus = ru.mesh.expressive.data.model.AttendanceType.ABSENT_ILLNESS,
            mark = 5
        ),
        LessonScheduleItem(
            id = "l3",
            subject = "История",
            lessonNumber = 3,
            startTime = "10:25",
            endTime = "11:10",
            room = "Каб. 210",
            attendanceStatus = ru.mesh.expressive.data.model.AttendanceType.LATE
        )
    )
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailedLessonCard(lesson = lessons[0], isCompact = false, onClick = {})
            DetailedLessonCard(lesson = lessons[1], isCompact = false, onClick = {})
            DetailedLessonCard(lesson = lessons[2], isCompact = true, onClick = {})
            DetailedLessonCard(lesson = lessons[0], isCompact = true, onClick = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 412, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ScheduleAbsenceLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        ScheduleAbsencePreviewContent()
    }
}

@Preview(showBackground = true, widthDp = 412, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ScheduleAbsenceDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        ScheduleAbsencePreviewContent()
    }
}

private fun parseTimeMinutes(raw: String): Int? {
    val clean = raw.trim().take(5)
    val parts = clean.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}

private fun computeActiveLessonTimerText(lessons: List<LessonScheduleItem>): String? {
    val cal = java.util.Calendar.getInstance()
    val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    val sorted = lessons.mapNotNull { l ->
        val start = parseTimeMinutes(l.startTime) ?: return@mapNotNull null
        val end = parseTimeMinutes(l.endTime) ?: return@mapNotNull null
        Triple(l, start, end)
    }.sortedBy { it.second }

    for ((lesson, start, end) in sorted) {
        if (nowMin in start until end) {
            val left = (end - nowMin).coerceAtLeast(1)
            return "Сейчас ${lesson.subject} • До конца урока: $left мин"
        }
    }
    for (i in 0 until sorted.lastIndex) {
        val currentEnd = sorted[i].third
        val nextStart = sorted[i + 1].second
        if (nowMin in currentEnd until nextStart) {
            val left = (nextStart - nowMin).coerceAtLeast(1)
            return "Перемена • До урока (${sorted[i + 1].first.subject}): $left мин"
        }
    }
    return null
}
