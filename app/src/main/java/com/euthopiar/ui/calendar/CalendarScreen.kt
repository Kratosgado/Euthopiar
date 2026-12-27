package com.euthopiar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.euthopiar.R
import com.euthopiar.ui.components.tvFocusable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private val Muted = Color.White.copy(alpha = 0.6f)
private val CellShape = RoundedCornerShape(8.dp)

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenShow: (CalendarShow) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var agenda by rememberSaveable { mutableStateOf(false) }
    var selectedEpochDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedEpochDay)

    Box(modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = CellShape)) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White
                    )
                }
                Text(
                    stringResource(R.string.calendar_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (state.isLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                }
                TextButton(onClick = { agenda = !agenda }, modifier = Modifier.tvFocusable(shape = CellShape)) {
                    Text(
                        stringResource(if (agenda) R.string.calendar_view_month else R.string.calendar_view_agenda),
                        color = Color.White
                    )
                }
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (agenda) {
                    val from = state.today.minusDays(CALENDAR_PAST_DAYS)
                    val upcoming = state.days.filterKeys { it >= from }.toSortedMap()
                    if (upcoming.isEmpty() && !state.isLoading) {
                        item { EmptyNote(stringResource(R.string.calendar_empty)) }
                    }
                    upcoming.forEach { (date, entries) ->
                        item(key = "day-$date") { DayHeading(date, state.today) }
                        items(entries, key = { it.key }) { EpisodeRow(it, onOpenShow) }
                    }
                } else {
                    item(key = "month") {
                        MonthPanel(state, selected) { selectedEpochDay = it.toEpochDay() }
                    }
                    item(key = "selected-heading") { DayHeading(selected, state.today) }
                    val entries = state.days[selected].orEmpty()
                    if (entries.isEmpty()) {
                        item(key = "selected-empty") {
                            EmptyNote(
                                stringResource(
                                    if (state.days.isEmpty() && !state.isLoading) R.string.calendar_empty
                                    else R.string.calendar_day_empty
                                )
                            )
                        }
                    }
                    items(entries, key = { it.key }) { EpisodeRow(it, onOpenShow) }
                }
            }
        }
    }
}

@Composable
private fun MonthPanel(state: CalendarUiState, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val locale = Locale.getDefault()
    val month = YearMonth.from(selected)
    val firstDayOfWeek = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val current = YearMonth.from(state.today)
    val firstMonth = current.minusMonths(1)
    val lastMonth = maxOf(current.plusMonths(1), state.days.keys.maxOrNull()?.let { YearMonth.from(it) } ?: current)

    fun show(target: YearMonth) = onSelect(if (target == current) state.today else target.atDay(1))

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (selected != state.today) {
                TextButton(onClick = { onSelect(state.today) }) {
                    Text(stringResource(R.string.calendar_today), color = Color.White)
                }
            }
            IconButton(onClick = { show(month.minusMonths(1)) }, enabled = month > firstMonth) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.calendar_previous_month),
                    tint = if (month > firstMonth) Color.White else Muted.copy(alpha = 0.25f)
                )
            }
            IconButton(onClick = { show(month.plusMonths(1)) }, enabled = month < lastMonth) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.calendar_next_month),
                    tint = if (month < lastMonth) Color.White else Muted.copy(alpha = 0.25f)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(7) { offset ->
                Text(
                    firstDayOfWeek.plus(offset.toLong()).getDisplayName(TextStyle.SHORT, locale),
                    color = Muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        monthGrid(month, firstDayOfWeek).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    DayCell(
                        day = day,
                        entries = state.days[day].orEmpty(),
                        inMonth = YearMonth.from(day) == month,
                        isToday = day == state.today,
                        isSelected = day == selected,
                        onClick = { if (YearMonth.from(day) in firstMonth..lastMonth) onSelect(day) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    entries: List<CalendarEntry>,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shows = entries.distinctBy { it.show.mediaId }
    val poster = shows.firstOrNull()?.show?.posterUrl
    Box(
        modifier
            .aspectRatio(0.72f)
            .tvFocusable(shape = CellShape)
            .clip(CellShape)
            .background(Color.White.copy(alpha = if (inMonth) 0.08f else 0f))
            .then(if (isSelected) Modifier.border(2.dp, Color.White, CellShape) else Modifier)
            .clickable(onClick = onClick)
    ) {
        if (poster != null) {
            AsyncImage(
                model = poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(if (inMonth) 0.8f else 0.3f)
            )
        }
        Text(
            day.dayOfMonth.toString(),
            color = when {
                isToday -> Color.Black
                inMonth -> Color.White
                else -> Muted
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(3.dp)
                .clip(CellShape)
                .background(
                    when {
                        isToday -> Color.White
                        poster != null -> Color.Black.copy(alpha = 0.6f)
                        else -> Color.Transparent
                    }
                )
                .padding(horizontal = 4.dp)
        )
        if (shows.size > 1) {
            Text(
                "+${shows.size - 1}",
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(CellShape)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun DayHeading(date: LocalDate, today: LocalDate) {
    val formatted = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    Text(
        if (date == today) "${stringResource(R.string.calendar_today)} · $formatted" else formatted,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun EpisodeRow(entry: CalendarEntry, onOpenShow: (CalendarShow) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusable(shape = CellShape)
            .clip(CellShape)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onOpenShow(entry.show) }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = entry.show.posterUrl ?: entry.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(48.dp).aspectRatio(2f / 3f).clip(CellShape)
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(entry.show.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "S${entry.season} E${entry.episode} · ${entry.title}",
                color = Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry.watched) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = stringResource(R.string.calendar_watched),
                tint = Muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
