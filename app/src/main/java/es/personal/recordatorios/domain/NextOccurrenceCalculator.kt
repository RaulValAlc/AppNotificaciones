package es.personal.recordatorios.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Cálculo puro (sin dependencias de Android) de las ocurrencias de un recordatorio.
 *
 * Todas las ocurrencias se calculan en hora local "de pared" ([LocalDateTime]). La conversión a un
 * instante concreto se hace en el último momento con [toEpochMillis], usando la zona horaria vigente.
 * Gracias a ello, un recordatorio de las 08:00 sigue sonando a las 08:00 después de un cambio de zona
 * horaria o de horario de verano.
 */
object NextOccurrenceCalculator {

    /**
     * Devuelve la primera ocurrencia **estrictamente posterior** a [after], o `null` si no hay más
     * ocurrencias (recordatorio único ya pasado o días personalizados vacíos).
     */
    fun nextAfter(schedule: ReminderSchedule, after: LocalDateTime): LocalDateTime? =
        when (schedule.repeatType) {
            RepeatType.ONCE ->
                schedule.startDate.atTime(schedule.time).takeIf { it.isAfter(after) }

            RepeatType.DAILY ->
                nextMatchingDay(schedule, after) { true }

            RepeatType.WEEKLY ->
                nextMatchingDay(schedule, after) { it.dayOfWeek == schedule.startDate.dayOfWeek }

            RepeatType.CUSTOM_DAYS ->
                if (schedule.weekDays.isEmpty()) {
                    null
                } else {
                    nextMatchingDay(schedule, after) { it.dayOfWeek in schedule.weekDays }
                }

            RepeatType.MONTHLY -> nextByPeriod(schedule, after, ChronoUnit.MONTHS)
            RepeatType.YEARLY -> nextByPeriod(schedule, after, ChronoUnit.YEARS)
        }

    /**
     * Convierte una hora local en milisegundos epoch para la zona indicada.
     *
     * Casos de horario de verano (comportamiento de [java.time.ZonedDateTime]):
     * - Hueco (p. ej. 02:30 el día que se adelanta el reloj): se desplaza hacia delante la duración
     *   del hueco (sonará a las 03:30).
     * - Solapamiento (p. ej. 02:30 el día que se retrasa el reloj): se usa la primera de las dos
     *   ocurrencias (el desfase anterior al cambio), por lo que solo suena una vez.
     */
    fun toEpochMillis(dateTime: LocalDateTime, zone: ZoneId): Long =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    /**
     * Recorre los días a partir de la fecha de referencia buscando el primero que cumple [matches].
     * Para reglas semanales basta con 8 días: un ciclo completo más el día de referencia, por si la
     * hora de hoy ya ha pasado.
     */
    private inline fun nextMatchingDay(
        schedule: ReminderSchedule,
        after: LocalDateTime,
        matches: (LocalDate) -> Boolean,
    ): LocalDateTime? {
        var date = maxOf(schedule.startDate, after.toLocalDate())
        repeat(8) {
            val candidate = date.atTime(schedule.time)
            if (matches(date) && candidate.isAfter(after)) return candidate
            date = date.plusDays(1)
        }
        return null
    }

    /**
     * Ocurrencias mensuales o anuales. Cada candidata se calcula **siempre desde la fecha de inicio**
     * (`inicio + k meses/años`) y no desde la ocurrencia anterior. `plusMonths`/`plusYears` ajustan al
     * último día válido del mes, así que un recordatorio del día 31 suena el 28/29 de febrero, el 30 de
     * abril y vuelve al 31 en marzo, en lugar de quedarse "arrastrado" al día 28.
     */
    private fun nextByPeriod(
        schedule: ReminderSchedule,
        after: LocalDateTime,
        unit: ChronoUnit,
    ): LocalDateTime? {
        val start = schedule.startDate.atTime(schedule.time)
        // Estimación de los periodos transcurridos; se retrocede uno por seguridad ante el ajuste de fin de mes.
        var k = maxOf(0L, unit.between(start, after) - 1)
        repeat(4) {
            val date = when (unit) {
                ChronoUnit.MONTHS -> schedule.startDate.plusMonths(k)
                else -> schedule.startDate.plusYears(k)
            }
            val candidate = date.atTime(schedule.time)
            if (candidate.isAfter(after)) return candidate
            k++
        }
        return null
    }
}
