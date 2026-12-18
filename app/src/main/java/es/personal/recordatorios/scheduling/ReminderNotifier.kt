package es.personal.recordatorios.scheduling

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import es.personal.recordatorios.MainActivity
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.scheduling.receivers.NotificationActionReceiver
import es.personal.recordatorios.ui.format.ReminderFormatter
import es.personal.recordatorios.ui.snooze.SnoozeActivity
import java.time.LocalDateTime

/** Crea el canal y publica las notificaciones de los recordatorios. */
class ReminderNotifier(private val context: Context) : ReminderNotifications {

    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_reminders_description)
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun show(reminder: Reminder, missedOccurrence: LocalDateTime?) {
        if (!canPostNotifications()) {
            Log.w(TAG, "No se puede mostrar el recordatorio ${reminder.id}: notificaciones no permitidas")
            return
        }
        val text = when {
            missedOccurrence != null -> context.getString(
                R.string.notification_late,
                ReminderFormatter.dateTime(context, missedOccurrence),
            )
            reminder.description.isNotBlank() -> reminder.description
            else -> null
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(reminder.title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            // Un grupo por recordatorio: si no, Android junta los avisos simultáneos y, al tocar el conjunto,
            // abre la app sin ir a ninguno y los descarta todos.
            .setGroup("reminder_${reminder.id}")
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(openReminderIntent(reminder.id))
            .addAction(
                R.drawable.ic_check,
                context.getString(R.string.notification_action_done),
                actionIntent(reminder.id, NotificationActionReceiver.ACTION_DONE, 0),
            )
            .addAction(
                R.drawable.ic_schedule,
                context.getString(R.string.notification_action_snooze_5),
                actionIntent(reminder.id, NotificationActionReceiver.ACTION_SNOOZE, 5),
            )
            .addAction(
                R.drawable.ic_schedule,
                context.getString(R.string.notification_action_snooze_more),
                snoozeChooserIntent(reminder.id),
            )
        if (text != null) {
            builder.setContentText(text)
            val bigText = if (missedOccurrence != null && reminder.description.isNotBlank()) {
                "${reminder.description}\n$text"
            } else {
                text
            }
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }
        try {
            manager.notify(notificationId(reminder.id), builder.build())
        } catch (e: SecurityException) {
            Log.e(TAG, "Permiso de notificaciones denegado", e)
        }
    }

    override fun cancel(reminderId: Long) = manager.cancel(notificationId(reminderId))

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return manager.areNotificationsEnabled()
    }

    private fun openReminderIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.parse("recordatorios://reminder/$reminderId"))
            .putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, reminderId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionIntent(reminderId: Long, action: String, minutes: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("recordatorios://action/$action/$minutes/$reminderId"))
            .putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
            .putExtra(NotificationActionReceiver.EXTRA_MINUTES, minutes)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun snoozeChooserIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, SnoozeActivity::class.java)
            .setData(Uri.parse("recordatorios://snooze/$reminderId"))
            .putExtra(SnoozeActivity.EXTRA_REMINDER_ID, reminderId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "recordatorios"
        private const val TAG = "ReminderNotifier"

        /** Un identificador por recordatorio: evita notificaciones duplicadas del mismo recordatorio. */
        fun notificationId(reminderId: Long): Int = reminderId.toInt()
    }
}
