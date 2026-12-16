package es.personal.recordatorios.domain

import java.time.LocalDateTime

/** Errores de validación de un recordatorio. */
enum class ValidationError {
    /** El título está vacío o solo contiene espacios. */
    EMPTY_TITLE,

    /** Repetición personalizada sin ningún día seleccionado. */
    NO_WEEK_DAYS,

    /** Recordatorio único con fecha y hora ya pasadas. */
    DATE_IN_PAST,
}

object ReminderValidator {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_DESCRIPTION_LENGTH = 500

    fun validate(title: String, schedule: ReminderSchedule, now: LocalDateTime): Set<ValidationError> =
        buildSet {
            if (title.isBlank()) add(ValidationError.EMPTY_TITLE)
            if (schedule.repeatType == RepeatType.CUSTOM_DAYS && schedule.weekDays.isEmpty()) {
                add(ValidationError.NO_WEEK_DAYS)
            }
            if (schedule.repeatType == RepeatType.ONCE &&
                NextOccurrenceCalculator.nextAfter(schedule, now) == null
            ) {
                add(ValidationError.DATE_IN_PAST)
            }
        }
}
