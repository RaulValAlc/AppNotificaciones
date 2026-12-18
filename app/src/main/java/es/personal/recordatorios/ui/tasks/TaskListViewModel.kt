package es.personal.recordatorios.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Task
import es.personal.recordatorios.data.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TaskListUiState(
    val isLoading: Boolean = true,
    /** Tareas mostradas como pendientes (puede incluir una recién completada, ver [TaskListViewModel]). */
    val pending: List<Task> = emptyList(),
    val completed: List<Task> = emptyList(),
) {
    val pendingCount: Int get() = pending.count { !it.isCompleted }
    val isEmpty: Boolean get() = pending.isEmpty() && completed.isEmpty()
}

sealed interface TaskEvent {
    data class Deleted(val tasks: List<Task>) : TaskEvent
    data class Error(val messageRes: Int) : TaskEvent
}

class TaskListViewModel(private val repository: TaskRepository) : ViewModel() {

    /**
     * Tareas recién completadas que siguen un instante en su sitio para que se vea la animación antes
     * de pasar al grupo de completadas. Solo afecta a la presentación: el cambio ya está guardado.
     */
    private val settling = MutableStateFlow<Set<Long>>(emptySet())
    private val settlingJobs = mutableMapOf<Long, Job>()

    val uiState: StateFlow<TaskListUiState> = combine(repository.observeAll(), settling) { tasks, settlingIds ->
        val (completed, pending) = tasks.partition { it.isCompleted && it.id !in settlingIds }
        TaskListUiState(
            isLoading = false,
            pending = pending,
            completed = completed.sortedByDescending { it.completedAt },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskListUiState())

    private val _events = Channel<TaskEvent>(Channel.BUFFERED)
    val events: Flow<TaskEvent> = _events.receiveAsFlow()

    fun add(title: String) {
        launchCatching { repository.add(title) }
    }

    fun rename(id: Long, title: String) {
        launchCatching { repository.rename(id, title) }
    }

    /** @param settleMillis tiempo que la tarea completada permanece en su sitio antes de moverse. */
    fun setCompleted(id: Long, completed: Boolean, settleMillis: Long = 0) {
        settlingJobs.remove(id)?.cancel()
        if (completed && settleMillis > 0) {
            settling.update { it + id }
            settlingJobs[id] = viewModelScope.launch {
                delay(settleMillis)
                settling.update { it - id }
                settlingJobs.remove(id)
            }
        } else {
            settling.update { it - id }
        }
        launchCatching { repository.setCompleted(id, completed) }
    }

    fun delete(task: Task) {
        launchCatching {
            if (repository.delete(task.id)) _events.send(TaskEvent.Deleted(listOf(task)))
        }
    }

    fun deleteCompleted() {
        launchCatching {
            val deleted = repository.deleteCompleted()
            if (deleted.isNotEmpty()) _events.send(TaskEvent.Deleted(deleted))
        }
    }

    fun restore(tasks: List<Task>) {
        launchCatching { repository.restore(tasks) }
    }

    fun reorder(orderedIds: List<Long>) {
        launchCatching { repository.reorder(orderedIds) }
    }

    private fun launchCatching(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _events.send(TaskEvent.Error(R.string.message_generic_error))
        }
    }
}
