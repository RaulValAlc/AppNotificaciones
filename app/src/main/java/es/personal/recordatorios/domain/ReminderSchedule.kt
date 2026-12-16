package es.personal.recordatorios.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Regla de programación de un recordatorio, expresada siempre en hora local "de pared".
 *
 * @property startDate fecha del recordatorio (si es único) o fecha a partir de la cual empieza a repetirse.
 * @property time hora del día (precisión de minutos).
 * @property weekDays días seleccionados; solo se usa con [RepeatType.CUSTOM_DAYS].
 */
data class ReminderSchedule(
    val startDate: LocalDate,
    val time: LocalTime,
    val repeatType: RepeatType,
    val weekDays: Set<DayOfWeek> = emptySet(),
)
