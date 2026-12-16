package es.personal.recordatorios.scheduling

import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderStore
import es.personal.recordatorios.data.toSchedule
import es.personal.recordatorios.domain.NextOccurrenceCalculator
import es.personal.recordatorios.domain.ReminderValidator
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.domain.ValidationError
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Punto único que mantiene sincronizados la base de datos, las alarmas y las notificaciones.
 * La usan tanto la interfaz como los BroadcastReceiver.
 *
 * Todas las operaciones se serializan con un [Mutex] para que, por ejemplo, una alarma que llega
 * mientras se reprograma todo tras un reinicio no produzca dos avisos.
 *
 * Política para avisos vencidos (dispositivo apagado, app detenida, cambio de hora…): cuando se
 * detecta que la próxima ocurrencia ya ha pasado, se muestra **un único aviso atrasado** por
 * recordatorio y se programa la siguiente ocurrencia futura (no se repiten todos los avisos perdidos).
 */
class ReminderManager(
    private val store: ReminderStore,
    private val scheduler: AlarmScheduling,
    private val notifications: ReminderNotifications,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val mutex = Mutex()

    sealed interface SaveResult {
        data class Saved(val id: Long, val exactAlarmsAllowed: Boolean) : SaveResult
        data class Invalid(val errors: Set<ValidationError>) : SaveResult
    }

    enum class ToggleResult { OK, EXPIRED, NOT_FOUND }

    /** Crea o actualiza un recordatorio (id = 0 para crear) y reprograma sus alarmas. */
    suspend fun save(reminder: Reminder): SaveResult = mutex.withLock {
        val now = nowLocal()
        val errors = ReminderValidator.validate(reminder.title, reminder.toSchedule(), now)
        if (errors.isNotEmpty()) return@withLock SaveResult.Invalid(errors)

        val normalized = reminder.copy(
            title = reminder.title.trim(),
            description = reminder.description.trim(),
            weekDays = if (reminder.repeatType == RepeatType.CUSTOM_DAYS) reminder.weekDays else emptySet(),
        )
        val prepared = normalized.copy(
            nextOccurrence = NextOccurrenceCalculator.nextAfter(normalized.toSchedule(), now),
            snoozedUntil = null,
        )
        val id = if (prepared.id == 0L) {
            store.insert(prepared)
        } else {
            store.update(prepared)
            prepared.id
        }
        val saved = prepared.copy(id = id)
        notifications.cancel(id)
        applyAlarms(saved)
        SaveResult.Saved(id, scheduler.canScheduleExactAlarms())
    }

    /** Activa o desactiva un recordatorio. Al activarlo se recalcula su próxima ocurrencia desde ahora. */
    suspend fun setEnabled(id: Long, enabled: Boolean): ToggleResult = mutex.withLock {
        val reminder = store.get(id) ?: return@withLock ToggleResult.NOT_FOUND
        val updated = if (enabled) {
            val next = NextOccurrenceCalculator.nextAfter(reminder.toSchedule(), nowLocal())
                ?: return@withLock ToggleResult.EXPIRED
            reminder.copy(enabled = true, nextOccurrence = next, snoozedUntil = null)
        } else {
            reminder.copy(enabled = false, snoozedUntil = null)
        }
        store.update(updated)
        if (!enabled) notifications.cancel(id)
        applyAlarms(updated)
        ToggleResult.OK
    }

    suspend fun delete(id: Long) = mutex.withLock {
        cancelAlarms(id)
        notifications.cancel(id)
        store.delete(id)
    }

    /**
     * Procesa una alarma recibida. Solo avisa si [key] coincide con la ocurrencia o aplazamiento
     * guardado: así se descartan alarmas obsoletas (recordatorio editado, ya procesado tras un reinicio,
     * etc.) y se evitan avisos duplicados.
     */
    suspend fun handleAlarm(id: Long, kind: AlarmKind, key: String) = mutex.withLock {
        val reminder = store.get(id) ?: return@withLock
        if (!reminder.enabled) return@withLock
        when (kind) {
            AlarmKind.OCCURRENCE -> {
                val occurrence = reminder.nextOccurrence ?: return@withLock
                if (occurrence.toString() != key) return@withLock
                notifications.show(reminder, occurrence.takeIf { isLate(it) })
                val updated = advance(reminder, occurrence)
                store.update(updated)
                scheduleOccurrence(updated)
            }

            AlarmKind.SNOOZE -> {
                val snoozedUntil = reminder.snoozedUntil ?: return@withLock
                if (snoozedUntil.toString() != key) return@withLock
                notifications.show(reminder, null)
                store.update(reminder.copy(snoozedUntil = null, lastTriggeredAt = nowMillis()))
            }
        }
    }

    /** Acción "Hecho": retira la notificación y anula un posible aplazamiento pendiente. */
    suspend fun markDone(id: Long) = mutex.withLock {
        notifications.cancel(id)
        val reminder = store.get(id) ?: return@withLock
        if (reminder.snoozedUntil != null) {
            scheduler.cancel(id, AlarmKind.SNOOZE)
            store.update(reminder.copy(snoozedUntil = null))
        }
    }

    /** Pospone el aviso [minutes] minutos desde ahora. */
    suspend fun snooze(id: Long, minutes: Int) = mutex.withLock {
        notifications.cancel(id)
        val reminder = store.get(id) ?: return@withLock
        if (!reminder.enabled) return@withLock
        val until = nowMillis() + minutes * 60_000L
        val updated = reminder.copy(snoozedUntil = until)
        store.update(updated)
        scheduler.schedule(id, AlarmKind.SNOOZE, until, until.toString())
    }

    /**
     * Revisa todos los recordatorios y vuelve a programar sus alarmas. Se llama tras reiniciar el
     * dispositivo, al cambiar la hora o la zona horaria, al cambiar el permiso de alarmas exactas, al
     * actualizar la app y al abrirla (por si el sistema borró las alarmas, p. ej. tras forzar la detención).
     */
    suspend fun rescheduleAll() = mutex.withLock {
        val now = nowMillis()
        for (reminder in store.getAll()) {
            if (!reminder.enabled) {
                cancelAlarms(reminder.id)
                continue
            }
            var updated = reminder
            val occurrence = reminder.nextOccurrence
            if (occurrence != null && toMillis(occurrence) <= now) {
                notifications.show(reminder, occurrence.takeIf { isLate(it) })
                updated = advance(updated, occurrence)
            }
            val snoozedUntil = updated.snoozedUntil
            if (snoozedUntil != null && snoozedUntil <= now) {
                notifications.show(reminder, null)
                updated = updated.copy(snoozedUntil = null, lastTriggeredAt = now)
            }
            if (updated != reminder) store.update(updated)
            applyAlarms(updated)
        }
    }

    /** Calcula la ocurrencia siguiente a [occurrence] sin "recuperar" ocurrencias ya pasadas. */
    private fun advance(reminder: Reminder, occurrence: LocalDateTime): Reminder {
        val reference = maxOf(occurrence, nowLocal())
        return reminder.copy(
            nextOccurrence = NextOccurrenceCalculator.nextAfter(reminder.toSchedule(), reference),
            lastTriggeredAt = nowMillis(),
        )
    }

    private fun applyAlarms(reminder: Reminder) {
        cancelAlarms(reminder.id)
        if (!reminder.enabled) return
        scheduleOccurrence(reminder)
        reminder.snoozedUntil?.let {
            scheduler.schedule(reminder.id, AlarmKind.SNOOZE, it, it.toString())
        }
    }

    private fun scheduleOccurrence(reminder: Reminder) {
        val next = reminder.nextOccurrence
        if (next == null) {
            scheduler.cancel(reminder.id, AlarmKind.OCCURRENCE)
        } else {
            scheduler.schedule(reminder.id, AlarmKind.OCCURRENCE, toMillis(next), next.toString())
        }
    }

    private fun cancelAlarms(id: Long) {
        scheduler.cancel(id, AlarmKind.OCCURRENCE)
        scheduler.cancel(id, AlarmKind.SNOOZE)
    }

    private fun isLate(occurrence: LocalDateTime) = nowMillis() - toMillis(occurrence) > LATE_THRESHOLD_MS

    private fun toMillis(dateTime: LocalDateTime) = NextOccurrenceCalculator.toEpochMillis(dateTime, zone())

    private fun nowLocal(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis()), zone())

    companion object {
        /** A partir de este retraso el aviso se marca como "atrasado". */
        const val LATE_THRESHOLD_MS = 2 * 60_000L
    }
}
