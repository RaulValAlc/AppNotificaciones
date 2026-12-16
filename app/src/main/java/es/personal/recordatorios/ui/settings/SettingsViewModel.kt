package es.personal.recordatorios.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.scheduling.ReminderManager
import es.personal.recordatorios.system.PermissionChecker
import es.personal.recordatorios.system.PermissionState
import es.personal.recordatorios.ui.format.ReminderFormatter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Mensaje con recurso de texto y argumentos de formato. */
data class UiMessage(val res: Int, val args: List<Any> = emptyList())

class SettingsViewModel(
    private val reminderManager: ReminderManager,
    private val permissionChecker: PermissionChecker,
) : ViewModel() {

    private val _permissions = MutableStateFlow(permissionChecker.check())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    fun refresh() {
        _permissions.value = permissionChecker.check()
    }

    /**
     * Crea un recordatorio real para dentro de 1-2 minutos. Usa exactamente el mismo camino que
     * cualquier otro recordatorio, así que sirve para comprobar la configuración del dispositivo
     * (por ejemplo, con la pantalla bloqueada).
     */
    fun createTestReminder(title: String, description: String) = viewModelScope.launch {
        val at = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).plusMinutes(2)
        val reminder = Reminder(
            title = title,
            description = description,
            startDate = at.toLocalDate(),
            time = at.toLocalTime(),
            repeatType = RepeatType.ONCE,
        )
        val message = try {
            when (reminderManager.save(reminder)) {
                is ReminderManager.SaveResult.Saved ->
                    UiMessage(R.string.test_reminder_created, listOf(ReminderFormatter.time(at.toLocalTime())))
                is ReminderManager.SaveResult.Invalid -> UiMessage(R.string.message_generic_error)
            }
        } catch (e: Exception) {
            UiMessage(R.string.message_generic_error)
        }
        _messages.send(message)
    }
}
