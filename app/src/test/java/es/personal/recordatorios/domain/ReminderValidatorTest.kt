package es.personal.recordatorios.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderValidatorTest {
    private val now = LocalDateTime.parse("2026-12-16T12:00")

    private fun schedule(date: String, time: String, type: RepeatType, days: Set<DayOfWeek> = emptySet()) =
        ReminderSchedule(LocalDate.parse(date), LocalTime.parse(time), type, days)

    @Test
    fun validReminder_hasNoErrors() {
        val errors = ReminderValidator.validate("La compra", schedule("2026-12-17", "15:35", RepeatType.ONCE), now)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun blankTitle_isRejected() {
        val errors = ReminderValidator.validate("   ", schedule("2026-12-17", "15:35", RepeatType.ONCE), now)
        assertEquals(setOf(ValidationError.EMPTY_TITLE), errors)
    }

    @Test
    fun onceInPast_isRejected() {
        val errors = ReminderValidator.validate("Algo", schedule("2026-12-16", "11:59", RepeatType.ONCE), now)
        assertEquals(setOf(ValidationError.DATE_IN_PAST), errors)
    }

    @Test
    fun onceAtCurrentMinute_isRejected() {
        val errors = ReminderValidator.validate("Algo", schedule("2026-12-16", "12:00", RepeatType.ONCE), now)
        assertEquals(setOf(ValidationError.DATE_IN_PAST), errors)
    }

    @Test
    fun recurringWithPastStartDate_isAllowed() {
        val errors = ReminderValidator.validate("Algo", schedule("2026-01-01", "08:00", RepeatType.DAILY), now)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun customWithoutDays_isRejected() {
        val errors = ReminderValidator.validate("Entrenar", schedule("2026-12-16", "18:00", RepeatType.CUSTOM_DAYS), now)
        assertEquals(setOf(ValidationError.NO_WEEK_DAYS), errors)
    }

    @Test
    fun multipleErrors_areReportedTogether() {
        val errors = ReminderValidator.validate("", schedule("2026-12-16", "18:00", RepeatType.CUSTOM_DAYS), now)
        assertEquals(setOf(ValidationError.EMPTY_TITLE, ValidationError.NO_WEEK_DAYS), errors)
    }
}
