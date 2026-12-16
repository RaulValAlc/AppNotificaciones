package es.personal.recordatorios.system

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import es.personal.recordatorios.scheduling.AlarmScheduling
import es.personal.recordatorios.scheduling.ReminderNotifier

/** Estado de los permisos y ajustes que afectan a la entrega de recordatorios. */
data class PermissionState(
    /** Permiso POST_NOTIFICATIONS concedido (siempre true antes de Android 13). */
    val notificationPermissionGranted: Boolean,
    /** Notificaciones de la app y del canal de recordatorios activadas. */
    val notificationsEnabled: Boolean,
    val exactAlarmsAllowed: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val isXiaomiFamily: Boolean,
) {
    /** Sin esto los recordatorios no llegan o pueden llegar tarde. */
    val hasCriticalIssues: Boolean get() = !notificationsEnabled || !exactAlarmsAllowed
}

class PermissionChecker(
    private val context: Context,
    private val scheduler: AlarmScheduling,
) {
    fun check(): PermissionState {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val channel = notificationManager.getNotificationChannel(ReminderNotifier.CHANNEL_ID)
        val channelEnabled = channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val powerManager = context.getSystemService(PowerManager::class.java)

        return PermissionState(
            notificationPermissionGranted = permissionGranted,
            notificationsEnabled = permissionGranted && appEnabled && channelEnabled,
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
            ignoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName),
            isXiaomiFamily = DeviceInfo.isXiaomiFamily,
        )
    }
}

object DeviceInfo {
    /** Xiaomi, Redmi y Poco (MIUI / HyperOS). */
    val isXiaomiFamily: Boolean
        get() = listOf(Build.MANUFACTURER, Build.BRAND).any {
            it.equals("xiaomi", ignoreCase = true) ||
                it.equals("redmi", ignoreCase = true) ||
                it.equals("poco", ignoreCase = true)
        }
}
