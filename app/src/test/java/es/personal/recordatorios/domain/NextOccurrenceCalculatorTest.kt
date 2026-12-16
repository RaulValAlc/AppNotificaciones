package es.personal.recordatorios.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class NextOccurrenceCalculatorTest {

    private fun schedule(
        start: String,
        time: String,
        type: RepeatType,
        days: Set<DayOfWeek> = emptySet(),
    ) = ReminderSchedule(LocalDate.parse(start), LocalTime.parse(time), type, days)

    private fun next(s: ReminderSchedule, after: String) =
        NextOccurrenceCalculator.nextAfter(s, LocalDateTime.parse(after))

    private fun dt(value: String) = LocalDateTime.parse(value)

    // ---------- Una vez ----------

    @Test
    fun once_inFuture_returnsThatMoment() {
        val s = schedule("2026-12-17", "15:35", RepeatType.ONCE)
        assertEquals(dt("2026-12-17T15:35"), next(s, "2026-12-16T10:00"))
    }

    @Test
    fun once_inPast_returnsNull() {
        val s = schedule("2026-12-15", "15:35", RepeatType.ONCE)
        assertNull(next(s, "2026-12-16T10:00"))
    }

    @Test
    fun once_exactlyNow_returnsNull_becauseResultMustBeStrictlyAfter() {
        val s = schedule("2026-12-16", "10:00", RepeatType.ONCE)
        assertNull(next(s, "2026-12-16T10:00"))
    }

    @Test
    fun once_oneSecondPastTheMinute_returnsNull() {
        val s = schedule("2026-12-16", "10:00", RepeatType.ONCE)
        assertNull(next(s, "2026-12-16T10:00:01"))
    }

    // ---------- Diario ----------

    @Test
    fun daily_beforeTimeToday_returnsToday() {
        val s = schedule("2026-12-01", "21:00", RepeatType.DAILY)
        assertEquals(dt("2026-12-16T21:00"), next(s, "2026-12-16T20:59"))
    }

    @Test
    fun daily_afterTimeToday_returnsTomorrow() {
        val s = schedule("2026-12-01", "21:00", RepeatType.DAILY)
        assertEquals(dt("2026-12-17T21:00"), next(s, "2026-12-16T21:00"))
    }

    @Test
    fun daily_startDateInFuture_returnsStartDate() {
        val s = schedule("2027-01-10", "08:00", RepeatType.DAILY)
        assertEquals(dt("2027-01-10T08:00"), next(s, "2026-12-16T09:00"))
    }

    @Test
    fun daily_crossesYearBoundary() {
        val s = schedule("2026-12-01", "21:00", RepeatType.DAILY)
        assertEquals(dt("2027-01-01T21:00"), next(s, "2026-12-31T22:00"))
    }

    @Test
    fun daily_atMidnight() {
        val s = schedule("2026-12-01", "00:00", RepeatType.DAILY)
        assertEquals(dt("2026-12-17T00:00"), next(s, "2026-12-16T00:00"))
    }

    @Test
    fun daily_crossesLeapDay() {
        val s = schedule("2028-02-01", "07:00", RepeatType.DAILY)
        assertEquals(dt("2028-02-29T07:00"), next(s, "2028-02-28T08:00"))
    }

    // ---------- Semanal ----------

    @Test
    fun weekly_usesWeekdayOfStartDate() {
        // 2027-01-04 es lunes.
        val s = schedule("2027-01-04", "08:00", RepeatType.WEEKLY)
        assertEquals(MONDAY, s.startDate.dayOfWeek)
        // Desde el miércoles 2027-01-06 → lunes 2027-01-11.
        assertEquals(dt("2027-01-11T08:00"), next(s, "2027-01-06T12:00"))
    }

    @Test
    fun weekly_sameDayAfterTime_jumpsOneWeek() {
        val s = schedule("2027-01-04", "08:00", RepeatType.WEEKLY)
        assertEquals(dt("2027-01-11T08:00"), next(s, "2027-01-04T08:00"))
    }

    @Test
    fun weekly_sameDayBeforeTime_returnsToday() {
        val s = schedule("2027-01-04", "08:00", RepeatType.WEEKLY)
        assertEquals(dt("2027-01-18T08:00"), next(s, "2027-01-18T07:59"))
    }

    // ---------- Días personalizados ----------

    @Test
    fun custom_mondayWednesdayFriday_fromFridayEvening_returnsMonday() {
        val s = schedule("2027-01-01", "18:00", RepeatType.CUSTOM_DAYS, setOf(MONDAY, WEDNESDAY, FRIDAY))
        // 2027-01-08 es viernes.
        assertEquals(FRIDAY, LocalDate.parse("2027-01-08").dayOfWeek)
        assertEquals(dt("2027-01-11T18:00"), next(s, "2027-01-08T18:30"))
    }

    @Test
    fun custom_fromMondayMorning_returnsSameMonday() {
        val s = schedule("2027-01-01", "18:00", RepeatType.CUSTOM_DAYS, setOf(MONDAY, WEDNESDAY, FRIDAY))
        assertEquals(dt("2027-01-11T18:00"), next(s, "2027-01-11T09:00"))
    }

    @Test
    fun custom_fromMondayAfterTime_returnsWednesday() {
        val s = schedule("2027-01-01", "18:00", RepeatType.CUSTOM_DAYS, setOf(MONDAY, WEDNESDAY, FRIDAY))
        assertEquals(dt("2027-01-13T18:00"), next(s, "2027-01-11T18:00"))
    }

    @Test
    fun custom_singleDay_afterTime_returnsSameDayNextWeek() {
        val s = schedule("2027-01-01", "18:00", RepeatType.CUSTOM_DAYS, setOf(MONDAY))
        assertEquals(dt("2027-01-18T18:00"), next(s, "2027-01-11T18:00"))
    }

    @Test
    fun custom_respectsFutureStartDate() {
        val s = schedule("2027-02-01", "18:00", RepeatType.CUSTOM_DAYS, setOf(WEDNESDAY))
        // 2027-02-03 es el primer miércoles a partir del 1 de febrero.
        assertEquals(dt("2027-02-03T18:00"), next(s, "2027-01-11T09:00"))
    }

    @Test
    fun custom_withoutDays_returnsNull() {
        val s = schedule("2027-01-01", "18:00", RepeatType.CUSTOM_DAYS, emptySet())
        assertNull(next(s, "2027-01-11T09:00"))
    }

    // ---------- Mensual ----------

    @Test
    fun monthly_day31_clampsToFebruary28InCommonYear() {
        val s = schedule("2027-01-31", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-02-28T10:00"), next(s, "2027-01-31T10:00"))
    }

    @Test
    fun monthly_day31_clampsToFebruary29InLeapYear() {
        val s = schedule("2028-01-31", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2028-02-29T10:00"), next(s, "2028-01-31T10:00"))
    }

    @Test
    fun monthly_day31_returnsTo31AfterShortMonth() {
        val s = schedule("2027-01-31", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-03-31T10:00"), next(s, "2027-02-28T10:00"))
    }

    @Test
    fun monthly_day31_clampsTo30InApril() {
        val s = schedule("2027-01-31", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-04-30T10:00"), next(s, "2027-03-31T10:00"))
    }

    @Test
    fun monthly_beforeTimeOnSameDay_returnsSameDay() {
        val s = schedule("2027-01-15", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-05-15T10:00"), next(s, "2027-05-15T09:00"))
    }

    @Test
    fun monthly_crossesYearBoundary() {
        val s = schedule("2026-01-20", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-01-20T10:00"), next(s, "2026-12-20T10:00"))
    }

    @Test
    fun monthly_startInFuture_returnsStart() {
        val s = schedule("2027-06-30", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2027-06-30T10:00"), next(s, "2026-12-16T10:00"))
    }

    @Test
    fun monthly_manyYearsLater_stillCorrect() {
        val s = schedule("2027-01-31", "10:00", RepeatType.MONTHLY)
        assertEquals(dt("2040-02-29T10:00"), next(s, "2040-02-01T00:00"))
    }

    // ---------- Anual ----------

    @Test
    fun yearly_sameDayNextYear() {
        val s = schedule("2026-12-24", "20:00", RepeatType.YEARLY)
        assertEquals(dt("2027-12-24T20:00"), next(s, "2026-12-24T20:00"))
    }

    @Test
    fun yearly_feb29_clampsTo28InCommonYears() {
        val s = schedule("2028-02-29", "09:00", RepeatType.YEARLY)
        assertEquals(dt("2029-02-28T09:00"), next(s, "2028-03-01T00:00"))
    }

    @Test
    fun yearly_feb29_returnsTo29InNextLeapYear() {
        val s = schedule("2028-02-29", "09:00", RepeatType.YEARLY)
        assertEquals(dt("2032-02-29T09:00"), next(s, "2031-03-01T00:00"))
    }

    @Test
    fun yearly_startInFuture_returnsStart() {
        val s = schedule("2027-03-10", "09:00", RepeatType.YEARLY)
        assertEquals(dt("2027-03-10T09:00"), next(s, "2026-12-16T09:00"))
    }

    // ---------- Zona horaria y horario de verano ----------

    private val madrid = ZoneId.of("Europe/Madrid")

    private fun utc(millis: Long) = Instant.ofEpochMilli(millis).toString()

    @Test
    fun toEpochMillis_normalWinterTime() {
        // Invierno en Madrid: UTC+1.
        val millis = NextOccurrenceCalculator.toEpochMillis(dt("2027-01-15T08:00"), madrid)
        assertEquals("2027-01-15T07:00:00Z", utc(millis))
    }

    @Test
    fun toEpochMillis_summerTime() {
        // Verano en Madrid: UTC+2.
        val millis = NextOccurrenceCalculator.toEpochMillis(dt("2027-07-15T08:00"), madrid)
        assertEquals("2027-07-15T06:00:00Z", utc(millis))
    }

    @Test
    fun toEpochMillis_springForwardGap_movesOneHourLater() {
        // 28/03/2027: a las 02:00 se pasa a las 03:00; las 02:30 no existen → 03:30 (UTC+2) = 01:30Z.
        val millis = NextOccurrenceCalculator.toEpochMillis(dt("2027-03-28T02:30"), madrid)
        assertEquals("2027-03-28T01:30:00Z", utc(millis))
    }

    @Test
    fun toEpochMillis_fallBackOverlap_usesFirstOccurrence() {
        // 31/10/2027: a las 03:00 se vuelve a las 02:00; las 02:30 existen dos veces → la primera (UTC+2).
        val millis = NextOccurrenceCalculator.toEpochMillis(dt("2027-10-31T02:30"), madrid)
        assertEquals("2027-10-31T00:30:00Z", utc(millis))
    }

    @Test
    fun daily_acrossDstChange_keepsWallClockTime() {
        val s = schedule("2027-03-01", "08:00", RepeatType.DAILY)
        val before = next(s, "2027-03-27T09:00")!!
        val after = next(s, before)!!
        assertEquals(dt("2027-03-28T08:00"), before)
        assertEquals(dt("2027-03-29T08:00"), after)
        // Entre ambos instantes solo pasan 23 horas reales, pero ambos son a las 08:00 locales.
        val hours = (NextOccurrenceCalculator.toEpochMillis(after, madrid) -
            NextOccurrenceCalculator.toEpochMillis(before, madrid)) / 3_600_000
        assertEquals(24L, hours)
        val beforeChange = next(s, "2027-03-26T09:00")!!
        val acrossChange = (NextOccurrenceCalculator.toEpochMillis(before, madrid) -
            NextOccurrenceCalculator.toEpochMillis(beforeChange, madrid)) / 3_600_000
        assertEquals(23L, acrossChange)
    }

    @Test
    fun sameWallClock_inDifferentZones_givesDifferentInstants() {
        val local = dt("2027-01-15T08:00")
        val madridMillis = NextOccurrenceCalculator.toEpochMillis(local, madrid)
        val canaryMillis = NextOccurrenceCalculator.toEpochMillis(local, ZoneId.of("Atlantic/Canary"))
        assertEquals(3_600_000L, canaryMillis - madridMillis)
    }

    private fun next(s: ReminderSchedule, after: LocalDateTime) = NextOccurrenceCalculator.nextAfter(s, after)
}
