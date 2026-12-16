package es.personal.recordatorios.ui.format

import android.content.Context
import es.personal.recordatorios.R
import es.personal.recordatorios.domain.ReminderSchedule
import es.personal.recordatorios.domain.RepeatType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Textos de fechas, horas y repeticiones en español. */
object ReminderFormatter {
    val spanish: Locale = Locale.forLanguageTag("es-ES")

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", spanish)
    private val shortDate = DateTimeFormatter.ofPattern("EEE d MMM", spanish)
    private val shortDateWithYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", spanish)
    private val longDate = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", spanish)
    private val dayAndMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", spanish)

    private val workDays = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
    )
    private val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    fun time(time: LocalTime): String = timeFormatter.format(time)

    fun time(epochMillis: Long): String =
        timeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    /** "Hoy", "Mañana" o una fecha corta ("Lun 21 dic"), con el año solo si no es el actual. */
    fun relativeDate(context: Context, date: LocalDate, today: LocalDate = LocalDate.now()): String =
        when (date) {
            today -> context.getString(R.string.date_today)
            today.plusDays(1) -> context.getString(R.string.date_tomorrow)
            today.minusDays(1) -> context.getString(R.string.date_yesterday)
            else -> (if (date.year == today.year) shortDate else shortDateWithYear).format(date).capitalized()
        }

    /** "Mañana, 15:35". */
    fun dateTime(context: Context, dateTime: LocalDateTime): String =
        context.getString(R.string.date_time_format, relativeDate(context, dateTime.toLocalDate()), time(dateTime.toLocalTime()))

    fun dateTime(context: Context, epochMillis: Long): String =
        dateTime(context, LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault()))

    /** "Jueves, 17 de diciembre de 2026". */
    fun longDate(date: LocalDate): String = longDate.format(date).capitalized()

    fun dayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, spanish)

    fun shortDayName(context: Context, day: DayOfWeek): String =
        context.resources.getStringArray(R.array.weekday_short)[day.value - 1]

    fun dayInitial(context: Context, day: DayOfWeek): String =
        context.resources.getStringArray(R.array.weekday_initial)[day.value - 1]

    /** Descripción legible de la repetición ("Cada lunes", "Lun, Mié, Vie", "Cada mes, el día 31"...). */
    fun repeatDescription(context: Context, schedule: ReminderSchedule): String = when (schedule.repeatType) {
        RepeatType.ONCE -> context.getString(R.string.repeat_once)
        RepeatType.DAILY -> context.getString(R.string.repeat_daily)
        RepeatType.WEEKLY -> context.getString(R.string.repeat_desc_weekly, dayName(schedule.startDate.dayOfWeek))
        RepeatType.MONTHLY -> context.getString(R.string.repeat_desc_monthly, schedule.startDate.dayOfMonth)
        RepeatType.YEARLY -> context.getString(R.string.repeat_desc_yearly, dayAndMonth.format(schedule.startDate))
        RepeatType.CUSTOM_DAYS -> when (schedule.weekDays) {
            DayOfWeek.entries.toSet() -> context.getString(R.string.repeat_daily)
            workDays -> context.getString(R.string.repeat_desc_weekdays)
            weekend -> context.getString(R.string.repeat_desc_weekend)
            else -> schedule.weekDays.sorted().joinToString(", ") { shortDayName(context, it) }
        }
    }

    fun repeatTypeLabel(context: Context, type: RepeatType): String = context.getString(
        when (type) {
            RepeatType.ONCE -> R.string.repeat_once
            RepeatType.DAILY -> R.string.repeat_daily
            RepeatType.WEEKLY -> R.string.repeat_weekly
            RepeatType.MONTHLY -> R.string.repeat_monthly
            RepeatType.YEARLY -> R.string.repeat_yearly
            RepeatType.CUSTOM_DAYS -> R.string.repeat_custom
        },
    )

    private fun String.capitalized(): String = replaceFirstChar { it.titlecase(spanish) }
}
