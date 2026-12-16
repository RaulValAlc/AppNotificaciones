package es.personal.recordatorios.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderRepository
import es.personal.recordatorios.domain.NextOccurrenceCalculator
import es.personal.recordatorios.domain.ReminderSchedule
import es.personal.recordatorios.domain.ReminderValidator
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.domain.ValidationError
import es.personal.recordatorios.scheduling.ReminderManager
import es.personal.recordatorios.ui.Routes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class ReminderEditUiState(
    val isLoading: Boolean = false,
    val isNew: Boolean = true,
    val title: String = "",
    val description: String = "",
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.of(9, 0),
    val repeatType: RepeatType = RepeatType.ONCE,
    val weekDays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    /** Los errores del título solo se muestran tras intentar guardar, para no marcar en rojo un formulario recién abierto. */
    val showAllErrors: Boolean = false,
    val isSaving: Boolean = false,
) {
    val schedule: ReminderSchedule get() = ReminderSchedule(date, time, repeatType, weekDays)

    val errors: Set<ValidationError> get() = ReminderValidator.validate(title, schedule, LocalDateTime.now())

    /** Próximo aviso con los datos actuales del formulario (vista previa). */
    val nextOccurrence: LocalDateTime? get() = NextOccurrenceCalculator.nextAfter(schedule, LocalDateTime.now())
}

sealed interface EditEvent {
    /** Guardado correcto; [messageRes] es el mensaje a mostrar. */
    data class Finished(val messageRes: Int) : EditEvent
    data class Error(val messageRes: Int) : EditEvent
}

class ReminderEditViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: ReminderRepository,
    private val reminderManager: ReminderManager,
) : ViewModel() {

    private val reminderId: Long = savedStateHandle[Routes.ARG_REMINDER_ID] ?: Routes.NEW_REMINDER_ID

    /** Recordatorio original al editar: conserva campos que el formulario no modifica. */
    private var original: Reminder? = null

    private val _uiState = MutableStateFlow(newReminderState())
    val uiState: StateFlow<ReminderEditUiState> = _uiState.asStateFlow()

    private val _events = Channel<EditEvent>(Channel.BUFFERED)
    val events: Flow<EditEvent> = _events.receiveAsFlow()

    init {
        if (reminderId != Routes.NEW_REMINDER_ID) load(reminderId)
    }

    private fun load(id: Long) {
        _uiState.update { it.copy(isLoading = true, isNew = false) }
        viewModelScope.launch {
            val reminder = try {
                repository.get(id)
            } catch (e: Exception) {
                null
            }
            if (reminder == null) {
                _events.send(EditEvent.Finished(R.string.message_reminder_not_found))
                return@launch
            }
            original = reminder
            _uiState.value = ReminderEditUiState(
                isLoading = false,
                isNew = false,
                title = reminder.title,
                description = reminder.description,
                date = reminder.startDate,
                time = reminder.time,
                repeatType = reminder.repeatType,
                weekDays = reminder.weekDays,
                enabled = reminder.enabled,
            )
        }
    }

    fun onTitleChange(value: String) =
        _uiState.update { it.copy(title = value.take(ReminderValidator.MAX_TITLE_LENGTH)) }

    fun onDescriptionChange(value: String) =
        _uiState.update { it.copy(description = value.take(ReminderValidator.MAX_DESCRIPTION_LENGTH)) }

    fun onDateChange(value: LocalDate) = _uiState.update { it.copy(date = value) }

    fun onTimeChange(value: LocalTime) = _uiState.update { it.copy(time = value) }

    fun onEnabledChange(value: Boolean) = _uiState.update { it.copy(enabled = value) }

    fun onRepeatTypeChange(value: RepeatType) = _uiState.update { state ->
        // Al pasar a días personalizados se preselecciona el día de la fecha elegida.
        val days = if (value == RepeatType.CUSTOM_DAYS && state.weekDays.isEmpty()) {
            setOf(state.date.dayOfWeek)
        } else {
            state.weekDays
        }
        state.copy(repeatType = value, weekDays = days)
    }

    fun onWeekDayToggle(day: DayOfWeek) = _uiState.update { state ->
        state.copy(weekDays = if (day in state.weekDays) state.weekDays - day else state.weekDays + day)
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        if (state.errors.isNotEmpty()) {
            _uiState.update { it.copy(showAllErrors = true) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val base = original ?: Reminder(
                title = "", startDate = state.date, time = state.time, repeatType = state.repeatType,
            )
            val reminder = base.copy(
                title = state.title,
                description = state.description,
                startDate = state.date,
                time = state.time,
                repeatType = state.repeatType,
                weekDays = state.weekDays,
                enabled = state.enabled,
            )
            try {
                when (val result = reminderManager.save(reminder)) {
                    is ReminderManager.SaveResult.Saved -> _events.send(
                        EditEvent.Finished(
                            when {
                                !state.enabled -> R.string.message_saved_disabled
                                !result.exactAlarmsAllowed -> R.string.message_saved_inexact
                                else -> R.string.message_saved
                            },
                        ),
                    )
                    is ReminderManager.SaveResult.Invalid ->
                        _uiState.update { it.copy(showAllErrors = true) }
                }
            } catch (e: Exception) {
                _events.send(EditEvent.Error(R.string.message_generic_error))
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun delete() {
        val id = original?.id ?: return
        viewModelScope.launch {
            try {
                reminderManager.delete(id)
                _events.send(EditEvent.Finished(R.string.message_reminder_deleted))
            } catch (e: Exception) {
                _events.send(EditEvent.Error(R.string.message_generic_error))
            }
        }
    }

    private companion object {
        /** Valores por defecto: la siguiente hora en punto (mañana si ya es muy tarde). */
        fun newReminderState(): ReminderEditUiState {
            val next = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1)
            return ReminderEditUiState(date = next.toLocalDate(), time = next.toLocalTime())
        }
    }
}
