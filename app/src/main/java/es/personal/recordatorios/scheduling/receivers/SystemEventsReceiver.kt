package es.personal.recordatorios.scheduling.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Reprograma todas las alarmas ante eventos que las invalidan o las borran:
 * reinicio, actualización de la app, cambio de hora o zona horaria y cambio del permiso de
 * alarmas exactas.
 */
class SystemEventsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        runAsync(context, TAG) { it.reminderManager.rescheduleAll() }
    }

    private companion object {
        const val TAG = "SystemEventsReceiver"
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (API 31+).
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
