package es.personal.recordatorios.ui.snooze

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.R
import es.personal.recordatorios.RecordatoriosApp
import es.personal.recordatorios.ui.theme.RecordatoriosTheme
import kotlinx.coroutines.launch

/**
 * Diálogo para posponer un recordatorio desde la notificación (5, 10 o 30 minutos).
 *
 * Android solo muestra tres botones por notificación ("Hecho", "Posponer 5 min" y "Posponer…"), así que
 * el resto de opciones se ofrecen aquí. Se puede mostrar sobre la pantalla de bloqueo para no obligar a
 * desbloquear el teléfono; no da acceso a nada más de la app.
 */
class SnoozeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()

        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0) {
            finish()
            return
        }
        setContent {
            RecordatoriosTheme {
                SnoozeDialog(
                    onSnooze = { minutes ->
                        val container = (application as RecordatoriosApp).container
                        // Ámbito de la aplicación: la operación termina aunque la actividad se cierre ya.
                        container.applicationScope.launch { container.reminderManager.snooze(reminderId, minutes) }
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        val SNOOZE_OPTIONS_MINUTES = listOf(5, 10, 30)
    }
}

@Composable
private fun SnoozeDialog(onSnooze: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.snooze_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SnoozeActivity.SNOOZE_OPTIONS_MINUTES.forEach { minutes ->
                    FilledTonalButton(onClick = { onSnooze(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text(pluralStringResource(R.plurals.snooze_option, minutes, minutes))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
