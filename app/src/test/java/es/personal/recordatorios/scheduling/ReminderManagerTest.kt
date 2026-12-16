package es.personal.recordatorios.scheduling

import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderStore
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.domain.ValidationError
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Pruebas de la lógica de programación con dobles en memoria (sin Android). */
class ReminderManagerTest {

    private class FakeStore : ReminderStore {
        val items = linkedMapOf<Long, Reminder>()
        private var nextId = 1L
        override suspend fun getAll() = items.values.toList()
        override suspend fun get(id: Long) = items[id]
        override suspend fun insert(reminder: Reminder): Long {
            val id = nextId++
            items[id] = reminder.copy(id = id)
            return id
        }
        override suspend fun update(reminder: Reminder) {
            items[reminder.id] = reminder
        }
        override suspend fun delete(id: Long) {
            items.remove(id)
        }
    }

    private class FakeScheduler : AlarmScheduling {
        var exact = true
        /** Alarmas activas: (id, tipo) → (instante, clave). */
        val alarms = mutableMapOf<Pair<Long, AlarmKind>, Pair<Long, String>>()
        override fun canScheduleExactAlarms() = exact
        override fun schedule(reminderId: Long, kind: AlarmKind, triggerAtMillis: Long, key: String) {
            alarms[reminderId to kind] = triggerAtMillis to key
        }
        override fun cancel(reminderId: Long, kind: AlarmKind) {
            alarms.remove(reminderId to kind)
        }
    }

    private class FakeNotifications : ReminderNotifications {
        val shown = mutableListOf<Pair<Long, LocalDateTime?>>()
        val cancelled = mutableListOf<Long>()
        override fun show(reminder: Reminder, missedOccurrence: LocalDateTime?) {
            shown += reminder.id to missedOccurrence
        }
        override fun cancel(reminderId: Long) {
            cancelled += reminderId
        }
    }

    private val zone = ZoneId.of("Europe/Madrid")
    private var now = LocalDateTime.parse("2026-12-16T12:00")
    private lateinit var store: FakeStore
    private lateinit var scheduler: FakeScheduler
    private lateinit var notifications: FakeNotifications
    private lateinit var manager: ReminderManager

    private fun millis(dateTime: LocalDateTime) = dateTime.atZone(zone).toInstant().toEpochMilli()
    private fun millis(value: String) = millis(LocalDateTime.parse(value))

    @Before
    fun setUp() {
        store = FakeStore()
        scheduler = FakeScheduler()
        notifications = FakeNotifications()
        manager = ReminderManager(store, scheduler, notifications, nowMillis = { millis(now) }, zone = { zone })
    }

    private fun reminder(
        date: String,
        time: String,
        type: RepeatType = RepeatType.ONCE,
        title: String = "La compra",
    ) = Reminder(title = title, startDate = LocalDate.parse(date), time = LocalTime.parse(time), repeatType = type)

    private fun saveOk(r: Reminder): Long = runBlocking {
        val result = manager.save(r)
        assertTrue("Se esperaba guardado correcto: $result", result is ReminderManager.SaveResult.Saved)
        (result as ReminderManager.SaveResult.Saved).id
    }

    @Test
    fun save_futureOnce_schedulesExactOccurrence() {
        val id = saveOk(reminder("2026-12-17", "15:35"))
        val alarm = scheduler.alarms[id to AlarmKind.OCCURRENCE]
        assertNotNull(alarm)
        assertEquals(millis("2026-12-17T15:35"), alarm!!.first)
        assertEquals("2026-12-17T15:35", alarm.second)
    }

    @Test
    fun save_trimsTitle() {
        val id = saveOk(reminder("2026-12-17", "15:35", title = "  La compra  "))
        assertEquals("La compra", store.items[id]!!.title)
    }

    @Test
    fun save_pastOnce_isRejectedAndNotStored() = runBlocking {
        val result = manager.save(reminder("2026-12-16", "11:00"))
        assertEquals(ReminderManager.SaveResult.Invalid(setOf(ValidationError.DATE_IN_PAST)), result)
        assertTrue(store.items.isEmpty())
        assertTrue(scheduler.alarms.isEmpty())
    }

    @Test
    fun save_disabled_doesNotScheduleAlarm() {
        val id = saveOk(reminder("2026-12-17", "15:35").copy(enabled = false))
        assertTrue(scheduler.alarms.isEmpty())
        assertNotNull(store.items[id]!!.nextOccurrence)
    }

    @Test
    fun alarm_daily_notifiesAndSchedulesNextDay() = runBlocking {
        val id = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY))
        now = LocalDateTime.parse("2026-12-16T21:00")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-16T21:00")
        assertEquals(listOf(id to null), notifications.shown)
        assertEquals(LocalDateTime.parse("2026-12-17T21:00"), store.items[id]!!.nextOccurrence)
        assertEquals(millis("2026-12-17T21:00"), scheduler.alarms[id to AlarmKind.OCCURRENCE]!!.first)
    }

    @Test
    fun alarm_deliveredTwice_notifiesOnlyOnce() = runBlocking {
        val id = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY))
        now = LocalDateTime.parse("2026-12-16T21:00")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-16T21:00")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-16T21:00")
        assertEquals(1, notifications.shown.size)
    }

    @Test
    fun alarm_staleKeyAfterEdit_isIgnored() = runBlocking {
        val id = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY))
        saveOk(store.items[id]!!.copy(time = LocalTime.parse("22:00")))
        now = LocalDateTime.parse("2026-12-16T21:00")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-16T21:00")
        assertTrue(notifications.shown.isEmpty())
        assertEquals("2026-12-16T22:00", scheduler.alarms[id to AlarmKind.OCCURRENCE]!!.second)
    }

    @Test
    fun alarm_once_completesReminder() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35"))
        now = LocalDateTime.parse("2026-12-17T15:35")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-17T15:35")
        assertEquals(1, notifications.shown.size)
        assertNull(store.items[id]!!.nextOccurrence)
        assertNull(scheduler.alarms[id to AlarmKind.OCCURRENCE])
    }

    @Test
    fun alarm_forDisabledReminder_isIgnored() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35"))
        manager.setEnabled(id, false)
        now = LocalDateTime.parse("2026-12-17T15:35")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-17T15:35")
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun alarm_forDeletedReminder_isIgnored() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35"))
        manager.delete(id)
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-17T15:35")
        assertTrue(notifications.shown.isEmpty())
        assertTrue(scheduler.alarms.isEmpty())
    }

    @Test
    fun alarm_deliveredLate_skipsMissedOccurrencesAndMarksLate() = runBlocking {
        val id = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY))
        // La alarma llega con 3 días de retraso.
        now = LocalDateTime.parse("2026-12-19T22:00")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-16T21:00")
        assertEquals(listOf(id to LocalDateTime.parse("2026-12-16T21:00")), notifications.shown)
        assertEquals(LocalDateTime.parse("2026-12-20T21:00"), store.items[id]!!.nextOccurrence)
    }

    @Test
    fun snooze_schedulesSnoozeAlarm_andFiresOnce() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35"))
        now = LocalDateTime.parse("2026-12-17T15:35")
        manager.handleAlarm(id, AlarmKind.OCCURRENCE, "2026-12-17T15:35")
        manager.snooze(id, 10)

        val snoozeAt = millis("2026-12-17T15:45")
        assertEquals(snoozeAt, store.items[id]!!.snoozedUntil)
        assertEquals(snoozeAt, scheduler.alarms[id to AlarmKind.SNOOZE]!!.first)
        assertTrue(id in notifications.cancelled)

        now = LocalDateTime.parse("2026-12-17T15:45")
        manager.handleAlarm(id, AlarmKind.SNOOZE, snoozeAt.toString())
        manager.handleAlarm(id, AlarmKind.SNOOZE, snoozeAt.toString())
        assertEquals(2, notifications.shown.size) // aviso original + aviso pospuesto
        assertNull(store.items[id]!!.snoozedUntil)
    }

    @Test
    fun markDone_cancelsPendingSnooze() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35", RepeatType.DAILY))
        manager.snooze(id, 5)
        manager.markDone(id)
        assertNull(store.items[id]!!.snoozedUntil)
        assertNull(scheduler.alarms[id to AlarmKind.SNOOZE])
        assertNotNull(scheduler.alarms[id to AlarmKind.OCCURRENCE])
    }

    @Test
    fun disable_cancelsAllAlarms_andEnableRecalculatesFromNow() = runBlocking {
        val id = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY))
        manager.snooze(id, 5)
        assertEquals(ReminderManager.ToggleResult.OK, manager.setEnabled(id, false))
        assertTrue(scheduler.alarms.isEmpty())

        now = LocalDateTime.parse("2026-12-20T22:00")
        assertEquals(ReminderManager.ToggleResult.OK, manager.setEnabled(id, true))
        assertEquals(LocalDateTime.parse("2026-12-21T21:00"), store.items[id]!!.nextOccurrence)
        assertNotNull(scheduler.alarms[id to AlarmKind.OCCURRENCE])
    }

    @Test
    fun enable_expiredOnce_returnsExpired() = runBlocking {
        val id = saveOk(reminder("2026-12-17", "15:35").copy(enabled = false))
        now = LocalDateTime.parse("2026-12-18T10:00")
        assertEquals(ReminderManager.ToggleResult.EXPIRED, manager.setEnabled(id, true))
        assertTrue(scheduler.alarms.isEmpty())
    }

    @Test
    fun rescheduleAll_afterReboot_restoresFutureAlarms() = runBlocking {
        val id = saveOk(reminder("2026-12-20", "08:00", RepeatType.WEEKLY))
        scheduler.alarms.clear() // el reinicio borra las alarmas
        manager.rescheduleAll()
        assertEquals(millis("2026-12-20T08:00"), scheduler.alarms[id to AlarmKind.OCCURRENCE]!!.first)
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun rescheduleAll_withMissedOccurrences_notifiesOnceAndAdvances() = runBlocking {
        val daily = saveOk(reminder("2026-12-16", "21:00", RepeatType.DAILY, "Preparar mochila"))
        val once = saveOk(reminder("2026-12-17", "10:00"))
        scheduler.alarms.clear()
        // El teléfono estuvo apagado hasta el día 18 a las 09:00.
        now = LocalDateTime.parse("2026-12-18T09:00")
        manager.rescheduleAll()

        assertEquals(2, notifications.shown.size)
        assertEquals(LocalDateTime.parse("2026-12-18T21:00"), store.items[daily]!!.nextOccurrence)
        assertNull(store.items[once]!!.nextOccurrence)
        assertNull(scheduler.alarms[once to AlarmKind.OCCURRENCE])

        // Una segunda llamada no repite los avisos.
        manager.rescheduleAll()
        assertEquals(2, notifications.shown.size)
    }

    @Test
    fun rescheduleAll_afterTimeZoneChange_keepsWallClockTime() = runBlocking {
        var currentZone = zone
        manager = ReminderManager(store, scheduler, notifications, nowMillis = { millis(now) }, zone = { currentZone })
        val id = saveOk(reminder("2026-12-20", "08:00", RepeatType.DAILY))
        currentZone = ZoneId.of("Atlantic/Canary")
        manager.rescheduleAll()
        val expected = LocalDateTime.parse("2026-12-20T08:00").atZone(currentZone).toInstant().toEpochMilli()
        assertEquals(expected, scheduler.alarms[id to AlarmKind.OCCURRENCE]!!.first)
    }

    @Test
    fun rescheduleAll_disabledReminder_staysCancelled() = runBlocking {
        val id = saveOk(reminder("2026-12-20", "08:00", RepeatType.DAILY))
        manager.setEnabled(id, false)
        manager.rescheduleAll()
        assertTrue(scheduler.alarms.isEmpty())
    }

    @Test
    fun save_reportsWhenExactAlarmsAreNotAllowed() = runBlocking {
        scheduler.exact = false
        val result = manager.save(reminder("2026-12-17", "15:35"))
        assertEquals(false, (result as ReminderManager.SaveResult.Saved).exactAlarmsAllowed)
    }
}
