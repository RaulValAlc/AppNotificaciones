package es.personal.recordatorios.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderRepository
import es.personal.recordatorios.data.ReminderStatus
import es.personal.recordatorios.data.status
import es.personal.recordatorios.data.toSchedule
import es.personal.recordatorios.domain.NextOccurrenceCalculator
import es.personal.recordatorios.scheduling.ReminderManager
import es.personal.recordatorios.system.PermissionChecker
import es.personal.recordatorios.system.PermissionState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Recordatorio preparado para mostrarse en la lista. */
data class ReminderListItem(
    val reminder: Reminder,
    val status: ReminderStatus,
    /** Próximo aviso: ocurrencia, aplazamiento o, si está desactivado, la que tendría si se activase. */
    val nextAt: LocalDateTime?,
)

data class ReminderListUiState(
    val isLoading: Boolean = true,
    val pending: List<ReminderListItem> = emptyList(),
    val disabled: List<ReminderListItem> = emptyList(),
    val completed: List<ReminderListItem> = emptyList(),
) {
    val isEmpty: Boolean get() = pending.isEmpty() && disabled.isEmpty() && completed.isEmpty()
}

class ReminderListViewModel(
    repository: ReminderRepository,
    private val reminderManager: ReminderManager,
    private val permissionChecker: PermissionChecker,
) : ViewModel() {

    val uiState: StateFlow<ReminderListUiState> = repository.observeAll()
        .map(::buildState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReminderListUiState())

    private val _permissions = MutableStateFlow(permissionChecker.check())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = _messages.receiveAsFlow()

    fun refreshPermissions() {
        _permissions.value = permissionChecker.check()
    }

    fun setEnabled(reminder: Reminder, enabled: Boolean) = viewModelScope.launch {
        val message = try {
            when (reminderManager.setEnabled(reminder.id, enabled)) {
                ReminderManager.ToggleResult.OK -> null
                ReminderManager.ToggleResult.EXPIRED -> R.string.message_reminder_expired
                ReminderManager.ToggleResult.NOT_FOUND -> R.string.message_reminder_not_found
            }
        } catch (e: Exception) {
            R.string.message_generic_error
        }
        message?.let { _messages.send(it) }
    }

    fun delete(reminder: Reminder) = viewModelScope.launch {
        val message = try {
            reminderManager.delete(reminder.id)
            R.string.message_reminder_deleted
        } catch (e: Exception) {
            R.string.message_generic_error
        }
        _messages.send(message)
    }

    private fun buildState(reminders: List<Reminder>): ReminderListUiState {
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val items = reminders.map { reminder ->
            val status = reminder.status
            val nextAt = when (status) {
                ReminderStatus.PENDING -> listOfNotNull(
                    reminder.nextOccurrence,
                    reminder.snoozedUntil?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone) },
                ).minOrNull()
                ReminderStatus.DISABLED -> NextOccurrenceCalculator.nextAfter(reminder.toSchedule(), now)
                ReminderStatus.COMPLETED -> null
            }
            ReminderListItem(reminder, status, nextAt)
        }
        val byNext = compareBy<ReminderListItem, LocalDateTime?>(nullsLast()) { it.nextAt }
            .thenBy { it.reminder.title.lowercase() }
        return ReminderListUiState(
            isLoading = false,
            pending = items.filter { it.status == ReminderStatus.PENDING }.sortedWith(byNext),
            disabled = items.filter { it.status == ReminderStatus.DISABLED }.sortedWith(byNext),
            completed = items.filter { it.status == ReminderStatus.COMPLETED }
                .sortedByDescending { it.reminder.lastTriggeredAt ?: it.reminder.createdAt },
        )
    }

}
