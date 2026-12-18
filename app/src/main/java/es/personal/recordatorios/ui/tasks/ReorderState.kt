package es.personal.recordatorios.ui.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Reordenación de una LazyColumn manteniendo pulsado y arrastrando, sin librerías externas.
 *
 * El elemento arrastrado se identifica por su clave; su desplazamiento se calcula respecto a la posición
 * que le asigna la lista en cada momento, así que sigue al dedo aunque la lista se reordene o se desplace.
 */
class ReorderState internal constructor(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val canReorder: (key: Any) -> Boolean,
    private val onMove: (key: Any, targetKey: Any, after: Boolean) -> Unit,
    private val onStart: () -> Unit,
    private val onDrop: () -> Unit,
) {
    /** Elemento que se está arrastrando, o `null`. */
    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** Elemento recién soltado que vuelve a su hueco con una animación. */
    internal var droppedKey by mutableStateOf<Any?>(null)
        private set
    internal val dropOffset = Animatable(0f)

    private var startOffset = 0
    private var dragged by mutableFloatStateOf(0f)

    private val draggedItem: LazyListItemInfo?
        get() = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggedKey }

    internal val translation: Float
        get() = draggedItem?.let { startOffset + dragged - it.offset } ?: 0f

    internal fun start(y: Float) {
        val position = y + listState.layoutInfo.viewportStartOffset
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            position >= it.offset && position <= it.offset + it.size
        } ?: return
        if (!canReorder(item.key)) return
        startOffset = item.offset
        dragged = 0f
        draggedKey = item.key
        onStart()
    }

    internal fun drag(deltaY: Float) {
        if (draggedKey == null) return
        dragged += deltaY
        moveIfNeeded()
    }

    internal fun end() {
        val key = draggedKey ?: return
        val offset = translation
        droppedKey = key
        draggedKey = null
        onDrop()
        scope.launch {
            dropOffset.snapTo(offset)
            dropOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 1f))
            if (droppedKey == key) droppedKey = null
        }
    }

    /**
     * Intercambia cuando el borde del elemento arrastrado supera el centro del vecino. Con este criterio
     * no hay vaivén aunque las filas tengan alturas distintas.
     */
    private fun moveIfNeeded() {
        val item = draggedItem ?: return
        val top = item.offset + translation
        val bottom = top + item.size
        val candidates = listState.layoutInfo.visibleItemsInfo.filter { it.key != item.key && canReorder(it.key) }
        val target = candidates.lastOrNull { it.index > item.index && bottom > it.offset + it.size / 2f }
            ?: candidates.firstOrNull { it.index < item.index && top < it.offset + it.size / 2f }
            ?: return
        // La lista se ancla al primer elemento visible: si es uno de los que se mueven, hay que fijar el scroll.
        val first = listState.firstVisibleItemIndex
        if (item.index == first || target.index == first) {
            listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
        }
        // Puede repetirse antes de que la lista se vuelva a medir (varios eventos en un fotograma), así que se
        // indica la posición respecto al vecino y no un intercambio: repetirlo no cambia el resultado.
        onMove(item.key, target.key, target.index > item.index)
    }

    /** Desplaza la lista mientras el elemento arrastrado sobresale por arriba o por abajo. */
    internal suspend fun autoScroll() {
        while (draggedKey != null) {
            withFrameNanos { }
            val item = draggedItem ?: continue
            val info = listState.layoutInfo
            val top = item.offset + translation
            val overflow = when {
                top < info.viewportStartOffset -> top - info.viewportStartOffset
                top + item.size > info.viewportEndOffset -> top + item.size - info.viewportEndOffset
                else -> 0f
            }
            if (overflow != 0f) {
                listState.scrollBy((overflow * 0.15f).coerceIn(-MAX_SCROLL_PER_FRAME, MAX_SCROLL_PER_FRAME))
                moveIfNeeded()
            }
        }
    }

    private companion object {
        const val MAX_SCROLL_PER_FRAME = 24f
    }
}

@Composable
fun rememberReorderState(
    listState: LazyListState,
    canReorder: (key: Any) -> Boolean,
    onMove: (key: Any, targetKey: Any, after: Boolean) -> Unit,
    onStart: () -> Unit,
    onDrop: () -> Unit,
): ReorderState {
    val scope = rememberCoroutineScope()
    val currentCanReorder by rememberUpdatedState(canReorder)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val state = remember(listState) {
        ReorderState(
            listState = listState,
            scope = scope,
            canReorder = { currentCanReorder(it) },
            onMove = { key, target, after -> currentOnMove(key, target, after) },
            onStart = { currentOnStart() },
            onDrop = { currentOnDrop() },
        )
    }
    val dragging = state.draggedKey != null
    LaunchedEffect(dragging) { if (dragging) state.autoScroll() }
    return state
}

/**
 * Detecta el gesto; se aplica a la LazyColumn.
 *
 * No se usa `detectDragGesturesAfterLongPress` porque recibe los eventos después que los hijos: un tirón
 * rápido se lo quedaría el scroll de la lista. Aquí, una vez iniciado el arrastre, los eventos se consumen
 * en la fase inicial, antes de que los vean el scroll, el deslizamiento de las filas o sus clics.
 */
fun Modifier.reorderContainer(state: ReorderState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        state.start(longPress.position.y)
        if (state.draggedKey == null) return@awaitEachGesture
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == longPress.id }
                if (change != null) state.drag(change.positionChange().y)
                event.changes.forEach { it.consume() }
            } while (change != null && change.pressed)
        } finally {
            state.end()
        }
    }
}

/** Posición de cada fila: sigue al dedo si se arrastra; si no, anima sus apariciones y movimientos. */
fun LazyItemScope.reorderItem(state: ReorderState, key: Any): Modifier = when (key) {
    state.draggedKey ->
        Modifier
            .zIndex(1f)
            .graphicsLayer {
                translationY = state.translation
                scaleX = 1.02f
                scaleY = 1.02f
            }
    state.droppedKey ->
        Modifier
            .zIndex(1f)
            .graphicsLayer { translationY = state.dropOffset.value }
    else -> Modifier.animateItem()
}
