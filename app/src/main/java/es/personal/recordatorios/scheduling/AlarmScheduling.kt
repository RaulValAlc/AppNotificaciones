package es.personal.recordatorios.scheduling

import es.personal.recordatorios.data.Reminder
import java.time.LocalDateTime

/** Tipo de alarma de un recordatorio. Cada recordatorio puede tener una alarma de cada tipo a la vez. */
enum class AlarmKind(val path: String) {
    /** Ocurrencia regular según la regla de repetición. */
    OCCURRENCE("occurrence"),

    /** Aviso pospuesto por el usuario desde la notificación. */
    SNOOZE("snooze");

    companion object {
        fun fromPath(path: String?): AlarmKind? = entries.firstOrNull { it.path == path }
    }
}

/** Abstracción de AlarmManager (permite probar [ReminderManager] sin Android). */
interface AlarmScheduling {
    fun canScheduleExactAlarms(): Boolean

    /**
     * Programa (o sustituye) la alarma [kind] del recordatorio.
     * @param key identifica la ocurrencia concreta; el receptor la compara con la base de datos
     *            para descartar alarmas obsoletas y evitar avisos duplicados.
     */
    fun schedule(reminderId: Long, kind: AlarmKind, triggerAtMillis: Long, key: String)

    fun cancel(reminderId: Long, kind: AlarmKind)
}

/** Abstracción del sistema de notificaciones. */
interface ReminderNotifications {
    /**
     * Muestra el aviso del recordatorio. Usa un identificador de notificación por recordatorio, de
     * modo que un nuevo aviso sustituye al anterior en lugar de duplicarse.
     * @param missedOccurrence si no es null, el aviso llega tarde (p. ej. el móvil estaba apagado).
     */
    fun show(reminder: Reminder, missedOccurrence: LocalDateTime?)

    fun cancel(reminderId: Long)
}
