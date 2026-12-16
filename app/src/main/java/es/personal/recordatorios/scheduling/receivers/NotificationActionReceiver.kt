package es.personal.recordatorios.scheduling.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Acciones de la notificación: "Hecho" y "Posponer". */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (id <= 0) return
        when (intent.action) {
            ACTION_DONE -> runAsync(context, TAG) { it.reminderManager.markDone(id) }
            ACTION_SNOOZE -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 0)
                if (minutes > 0) runAsync(context, TAG) { it.reminderManager.snooze(id, minutes) }
            }
        }
    }

    companion object {
        private const val TAG = "NotificationAction"
        const val ACTION_DONE = "es.personal.recordatorios.action.DONE"
        const val ACTION_SNOOZE = "es.personal.recordatorios.action.SNOOZE"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_MINUTES = "minutes"
    }
}
