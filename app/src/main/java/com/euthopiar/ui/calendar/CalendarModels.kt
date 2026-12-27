package com.euthopiar.ui.calendar

import com.euthopiar.core.model.MediaType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

internal const val CALENDAR_PAST_DAYS = 7L
internal const val CALENDAR_FUTURE_DAYS = 120L
internal const val CALENDAR_MAX_SHOWS = 100

/** A followed series whose episodes appear on the calendar. */
data class CalendarShow(
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val type: MediaType,
    val provider: String? = null
)

data class CalendarEntry(
    val show: CalendarShow,
    val season: Int,
    val episode: Int,
    val title: String,
    val thumbnail: String?,
    val date: LocalDate,
    val watched: Boolean = false
) {
    val key: String get() = "${show.mediaId}:$season:$episode"
}

/**
 * The local day an episode airs. Addons send either a plain date or a timestamp; midnight UTC
 * stands for a date with no known time, so it must not shift a day west of Greenwich.
 */
internal fun parseReleaseDate(raw: String?, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
    val value = raw?.trim().orEmpty()
    if (value.length < 10) return null
    return runCatching {
        if (value.length == 10) return@runCatching LocalDate.parse(value)
        val instant = Instant.parse(value)
        val utc = instant.atZone(ZoneOffset.UTC)
        if (utc.toLocalTime() == LocalTime.MIDNIGHT) utc.toLocalDate() else instant.atZone(zone).toLocalDate()
    }.getOrElse { runCatching { LocalDate.parse(value.take(10)) }.getOrNull() }
}

/** Entries from the previous month up to [CALENDAR_FUTURE_DAYS] ahead, grouped by day. */
internal fun groupByDay(entries: List<CalendarEntry>, today: LocalDate): Map<LocalDate, List<CalendarEntry>> {
    val from = YearMonth.from(today).minusMonths(1).atDay(1)
    val to = today.plusDays(CALENDAR_FUTURE_DAYS)
    return entries
        .filter { it.date in from..to }
        .distinctBy { it.key }
        .sortedWith(compareBy({ it.date }, { it.show.title.lowercase() }, { it.season }, { it.episode }))
        .groupBy { it.date }
}

/** Whole weeks covering [month], starting on [firstDayOfWeek]. */
internal fun monthGrid(month: YearMonth, firstDayOfWeek: DayOfWeek): List<List<LocalDate>> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    return generateSequence(start) { it.plusWeeks(1) }
        .takeWhile { !it.isAfter(month.atEndOfMonth()) }
        .map { weekStart -> List(7) { weekStart.plusDays(it.toLong()) } }
        .toList()
}
