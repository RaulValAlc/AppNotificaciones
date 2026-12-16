package es.personal.recordatorios.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import es.personal.recordatorios.scheduling.receivers.ReminderAlarmReceiver

/**
 * Programa alarmas con [AlarmManager].
 *
 * - Con permiso de alarmas exactas usa `setExactAndAllowWhileIdle` (suena a la hora exacta incluso en
 *   modo Doze).
 * - Sin permiso recurre a `setAndAllowWhileIdle`, que el sistema puede retrasar; la interfaz avisa al
 *   usuario de esta situación.
 *
 * Cada recordatorio tiene un PendingIntent distinto por tipo, identificado por la URI de datos del
 * Intent (`recordatorios://alarm/<tipo>/<id>`). Programar de nuevo sustituye la alarma existente.
 */
class AndroidAlarmScheduler(private val context: Context) : AlarmScheduling {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun schedule(reminderId: Long, kind: AlarmKind, triggerAtMillis: Long, key: String) {
        val intent = alarmIntent(reminderId, kind).putExtra(ReminderAlarmReceiver.EXTRA_KEY, key)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            // El permiso se ha retirado entre la comprobación y la llamada: alarma no exacta.
            Log.w(TAG, "Sin permiso de alarma exacta; se usa una alarma inexacta", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    override fun cancel(reminderId: Long, kind: AlarmKind) {
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, alarmIntent(reminderId, kind),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun alarmIntent(reminderId: Long, kind: AlarmKind): Intent =
        Intent(context, ReminderAlarmReceiver::class.java)
            .setAction(ReminderAlarmReceiver.ACTION_FIRE)
            .setData(Uri.parse("recordatorios://alarm/${kind.path}/$reminderId"))
            .putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            .putExtra(ReminderAlarmReceiver.EXTRA_KIND, kind.path)

    private companion object {
        const val TAG = "AlarmScheduler"
    }
}
