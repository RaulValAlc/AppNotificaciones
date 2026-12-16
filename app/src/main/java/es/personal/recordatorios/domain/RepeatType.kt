package es.personal.recordatorios.domain

/** Frecuencia de repetición de un recordatorio. */
enum class RepeatType {
    /** Una sola vez, en la fecha y hora indicadas. */
    ONCE,

    /** Todos los días a la misma hora. */
    DAILY,

    /** Cada semana, el mismo día de la semana que la fecha de inicio. */
    WEEKLY,

    /** Cada mes, el mismo día del mes que la fecha de inicio (o el último día si el mes es más corto). */
    MONTHLY,

    /** Cada año, el mismo día y mes que la fecha de inicio (29/02 pasa a 28/02 en años no bisiestos). */
    YEARLY,

    /** Los días de la semana seleccionados. */
    CUSTOM_DAYS,
}
