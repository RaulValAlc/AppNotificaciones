package es.personal.recordatorios

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import es.personal.recordatorios.ui.AppNavHost
import es.personal.recordatorios.ui.theme.RecordatoriosTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Recordatorio que hay que abrir porque el usuario pulsó su notificación. */
    private val reminderToOpen = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIntent(intent)
            // Al abrir la app se resincronizan las alarmas: recupera las borradas por el sistema
            // (p. ej. tras forzar la detención) y muestra los avisos vencidos.
            val container = (application as RecordatoriosApp).container
            container.applicationScope.launch { container.reminderManager.rescheduleAll() }
        }
        setContent {
            RecordatoriosTheme {
                AppNavHost(
                    reminderToOpen = reminderToOpen,
                    onReminderOpened = { reminderToOpen.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_OPEN_REMINDER_ID, -1L) ?: -1L
        if (id > 0) reminderToOpen.value = id
    }

    companion object {
        const val EXTRA_OPEN_REMINDER_ID = "open_reminder_id"
    }
}
