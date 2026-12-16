package es.personal.recordatorios.scheduling.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import es.personal.recordatorios.scheduling.AlarmKind

/** Recibe las alarmas de AlarmManager y delega en ReminderManager. */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val kind = AlarmKind.fromPath(intent.getStringExtra(EXTRA_KIND))
        val key = intent.getStringExtra(EXTRA_KEY)
        if (id <= 0 || kind == null || key == null) return

        runAsync(context, TAG) { container ->
            container.reminderManager.handleAlarm(id, kind, key)
        }
    }

    companion object {
        private const val TAG = "ReminderAlarmReceiver"
        const val ACTION_FIRE = "es.personal.recordatorios.action.FIRE_REMINDER"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_KIND = "kind"
        const val EXTRA_KEY = "key"
    }
}
