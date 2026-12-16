package es.personal.recordatorios

import android.content.Context

/** Información de versión sin necesidad de generar BuildConfig. */
object BuildConfigInfo {
    fun versionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }
}
