package es.personal.recordatorios.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import es.personal.recordatorios.domain.ReminderSchedule
import es.personal.recordatorios.domain.RepeatType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Recordatorio almacenado en Room.
 *
 * Estado derivado:
 * - **Pendiente**: activado y con [nextOccurrence] o [snoozedUntil].
 * - **Desactivado**: [enabled] = false.
 * - **Completado**: sin ocurrencias futuras ni aplazamiento (recordatorio único ya avisado).
 */
@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val startDate: LocalDate,
    val time: LocalTime,
    val repeatType: RepeatType,
    val weekDays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    /** Próxima ocurrencia programada, en hora local de pared; `null` si ya no quedan. */
    val nextOccurrence: LocalDateTime? = null,
    /** Instante (epoch ms) al que se ha pospuesto el aviso; `null` si no está pospuesto. */
    val snoozedUntil: Long? = null,
    /** Instante (epoch ms) del último aviso mostrado. */
    val lastTriggeredAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

fun Reminder.toSchedule(): ReminderSchedule = ReminderSchedule(startDate, time, repeatType, weekDays)

enum class ReminderStatus { PENDING, DISABLED, COMPLETED }

val Reminder.status: ReminderStatus
    get() = when {
        nextOccurrence == null && snoozedUntil == null -> ReminderStatus.COMPLETED
        !enabled -> ReminderStatus.DISABLED
        else -> ReminderStatus.PENDING
    }
