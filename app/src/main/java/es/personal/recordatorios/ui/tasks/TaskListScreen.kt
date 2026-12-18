package es.personal.recordatorios.ui.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Task
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.components.EmptyState
import es.personal.recordatorios.ui.components.ScreenHeader
import es.personal.recordatorios.ui.components.TasksIllustration
import es.personal.recordatorios.ui.components.confirmHaptic
import kotlinx.coroutines.flow.collectLatest

/** Tiempo que una tarea recién completada permanece en su sitio para que se vea la animación. */
private const val COMPLETED_SETTLE_MS = 550f

/** Filas de la lista. Pendientes y completadas comparten tipo para conservar su estado al cambiar de grupo. */
private sealed interface ListEntry {
    val key: Any

    data class Item(val task: Task) : ListEntry {
        override val key: Any get() = task.id
    }

    data class CompletedHeader(val count: Int) : ListEntry {
        override val key: Any get() = "completed_header"
    }
}

@Composable
fun TaskListScreen(
    viewModel: TaskListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    // El borrador de una tarea nueva se conserva aunque a mitad se edite otra.
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var scrollToNew by remember { mutableStateOf(false) }

    // Copia local del orden: cambia mientras se arrastra y se guarda al soltar.
    var pending by remember(state.pending) { mutableStateOf(state.pending) }
    val pendingIndex = remember(pending) { pending.withIndex().associate { (index, task) -> task.id to index } }
    val entries = remember(pending, state.completed) {
        buildList {
            pending.mapTo(this) { ListEntry.Item(it) }
            if (state.completed.isNotEmpty()) {
                add(ListEntry.CompletedHeader(state.completed.size))
                state.completed.mapTo(this) { ListEntry.Item(it) }
            }
        }
    }

    /** Coloca la tarea justo antes o después de [targetId]. Devuelve `false` si ya estaba ahí. */
    fun move(id: Any, targetId: Any, after: Boolean): Boolean {
        val task = pending.firstOrNull { it.id == id } ?: return false
        val reordered = pending.toMutableList().apply { remove(task) }
        val target = reordered.indexOfFirst { it.id == targetId }
        if (target < 0) return false
        reordered.add(if (after) target + 1 else target, task)
        if (reordered == pending) return false
        pending = reordered
        return true
    }

    val reorder = rememberReorderState(
        listState = listState,
        canReorder = { it in pendingIndex },
        onMove = { id, target, after ->
            if (move(id, target, after)) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        },
        onStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
        onDrop = { if (pending != state.pending) viewModel.reorder(pending.map { it.id }) },
    )

    fun moveNextTo(id: Long, neighborIndex: Int, after: Boolean) {
        val neighbor = pending.getOrNull(neighborIndex) ?: return
        if (move(id, neighbor.id, after)) viewModel.reorder(pending.map { it.id })
    }

    fun stopEditing() {
        editingId = null
        keyboard?.hide()
        focusManager.clearFocus()
    }

    fun submit() {
        val id = editingId
        if (id != null) {
            if (editText.text.isBlank()) return
            viewModel.rename(id, editText.text)
            stopEditing()
        } else if (draft.text.isNotBlank()) {
            viewModel.add(draft.text)
            draft = TextFieldValue()
            scrollToNew = true
        }
    }

    BackHandler(enabled = editingId != null) { stopEditing() }

    // Si la tarea en edición desaparece (p. ej. se desliza para borrarla), se cierra la edición.
    LaunchedEffect(state, editingId) {
        val id = editingId ?: return@LaunchedEffect
        if (!state.isLoading && (state.pending + state.completed).none { it.id == id }) stopEditing()
    }

    // Lleva a la vista la tarea recién añadida, que queda la última de las pendientes.
    LaunchedEffect(state.pending.lastOrNull()?.id) {
        if (!scrollToNew || state.pending.isEmpty()) return@LaunchedEffect
        scrollToNew = false
        val info = listState.layoutInfo
        val rowHeight = with(density) { 84.dp.roundToPx() }
        val bottom = info.viewportEndOffset - info.afterContentPadding
        val index = state.pending.size // El 0 es la cabecera.
        val previous = info.visibleItemsInfo.firstOrNull { it.index == index - 1 }
        val fits = previous != null && previous.offset + previous.size + rowHeight <= bottom
        if (!fits) listState.animateScrollToItem(index, -(bottom - rowHeight).coerceAtLeast(0))
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is TaskEvent.Deleted -> {
                    val count = event.tasks.size
                    val result = snackbarHostState.showSnackbar(
                        message = context.resources.getQuantityString(R.plurals.message_tasks_deleted, count, count),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restore(event.tasks)
                }
                is TaskEvent.Error -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
        ) {
            if (!state.isLoading) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .reorderContainer(reorder),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "header", contentType = "header") {
                        val count = state.pendingCount
                        ScreenHeader(
                            count = count,
                            countLabel = pluralStringResource(R.plurals.tasks_pending_label, count),
                            title = stringResource(if (state.isEmpty) R.string.tasks_title else R.string.tasks_all_done),
                        )
                    }
                    if (state.isEmpty) {
                        item(key = "empty", contentType = "empty") {
                            EmptyState(
                                title = stringResource(R.string.tasks_empty_title),
                                text = stringResource(R.string.tasks_empty_text),
                                modifier = Modifier.animateItem(),
                            ) { TasksIllustration() }
                        }
                    }
                    items(entries, key = { it.key }, contentType = { it::class }) { entry ->
                        when (entry) {
                            is ListEntry.CompletedHeader -> CompletedHeader(
                                count = entry.count,
                                onClear = viewModel::deleteCompleted,
                                modifier = Modifier.animateItem(),
                            )
                            is ListEntry.Item -> {
                                val task = entry.task
                                val index = pendingIndex[task.id]
                                TaskRow(
                                    task = task,
                                    isDragging = reorder.draggedKey == task.id,
                                    isEditing = editingId == task.id,
                                    onToggle = { checked ->
                                        if (checked) view.confirmHaptic()
                                        // Con las animaciones del sistema desactivadas, el cambio es inmediato.
                                        val scale = scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                                        viewModel.setCompleted(task.id, checked, (COMPLETED_SETTLE_MS * scale).toLong())
                                    },
                                    onClick = {
                                        editText = TextFieldValue(task.title, TextRange(task.title.length))
                                        editingId = task.id
                                        focusRequester.requestFocus()
                                        keyboard?.show()
                                    },
                                    onDelete = { viewModel.delete(task) },
                                    onMoveUp = if (index != null && index > 0) {
                                        { moveNextTo(task.id, index - 1, after = false) }
                                    } else {
                                        null
                                    },
                                    onMoveDown = if (index != null && index < pending.lastIndex) {
                                        { moveNextTo(task.id, index + 1, after = true) }
                                    } else {
                                        null
                                    },
                                    modifier = reorderItem(reorder, task.id),
                                )
                            }
                        }
                    }
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
        TaskComposer(
            value = if (editingId != null) editText else draft,
            onValueChange = { if (editingId != null) editText = it else draft = it },
            isEditing = editingId != null,
            onSubmit = ::submit,
            onCancelEdit = ::stopEditing,
            onDelete = {
                val task = (state.pending + state.completed).firstOrNull { it.id == editingId }
                stopEditing()
                task?.let(viewModel::delete)
            },
            focusRequester = focusRequester,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun CompletedHeader(count: Int, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${stringResource(R.string.tasks_completed)} · $count",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        TextButton(onClick = onClear) { Text(stringResource(R.string.tasks_clear_completed)) }
    }
}
