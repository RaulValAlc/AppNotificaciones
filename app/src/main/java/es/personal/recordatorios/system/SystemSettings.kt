package es.personal.recordatorios.system

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * Abre las pantallas de ajustes del sistema relacionadas con los recordatorios.
 *
 * Las pantallas específicas de Xiaomi/HyperOS no forman parte de la API pública de Android: se
 * intentan abrir y, si no existen en la versión instalada, se abre la ficha de la app como
 * alternativa. No se modifica ningún ajuste sin intervención del usuario.
 */
object SystemSettings {
    private const val TAG = "SystemSettings"

    fun openNotificationSettings(context: Context) = openFirstAvailable(
        context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        appDetailsIntent(context),
    )

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            openFirstAvailable(
                context,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)),
                appDetailsIntent(context),
            )
        } else {
            openAppDetails(context)
        }
    }

    /** Muestra el diálogo del sistema para excluir la app de la optimización de batería. */
    @SuppressLint("BatteryLife") // Uso legítimo: app de recordatorios que necesita avisar a su hora.
    fun requestIgnoreBatteryOptimizations(context: Context) = openFirstAvailable(
        context,
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        appDetailsIntent(context),
    )

    /** Pantalla de "Inicio automático" de MIUI/HyperOS. */
    fun openXiaomiAutostart(context: Context) = openFirstAvailable(
        context,
        Intent().setComponent(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
        ),
        appDetailsIntent(context),
    )

    /** Ajuste "Ahorro de batería" por app de MIUI/HyperOS. */
    fun openXiaomiBatterySaver(context: Context) = openFirstAvailable(
        context,
        Intent("miui.intent.action.HIDDENAPPS_CONFIG_ACTIVITY")
            .putExtra("package_name", context.packageName)
            .putExtra("package_label", context.applicationInfo.loadLabel(context.packageManager)),
        appDetailsIntent(context),
    )

    fun openAppDetails(context: Context) = openFirstAvailable(context, appDetailsIntent(context))

    private fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))

    private fun packageUri(context: Context): Uri = Uri.parse("package:${context.packageName}")

    /** Prueba los Intents en orden y abre el primero que el sistema acepte. */
    private fun openFirstAvailable(context: Context, vararg intents: Intent): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: Exception) {
                // ActivityNotFoundException o SecurityException en pantallas propias del fabricante.
                Log.i(TAG, "No disponible: $intent", e)
            }
        }
        return false
    }
}
