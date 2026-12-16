package es.personal.recordatorios.scheduling.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.util.Log
import es.personal.recordatorios.AppContainer
import es.personal.recordatorios.RecordatoriosApp
import kotlinx.coroutines.launch

/**
 * Ejecuta [block] en segundo plano manteniendo vivo el broadcast con `goAsync()` hasta que termina.
 * El sistema concede unos 10 s, de sobra para unas pocas operaciones de Room.
 */
internal fun BroadcastReceiver.runAsync(
    context: Context,
    tag: String,
    block: suspend (AppContainer) -> Unit,
) {
    val pendingResult = goAsync()
    val container = (context.applicationContext as RecordatoriosApp).container
    container.applicationScope.launch {
        try {
            block(container)
        } catch (e: Exception) {
            Log.e(tag, "Error procesando el broadcast", e)
        } finally {
            pendingResult.finish()
        }
    }
}
