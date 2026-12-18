package es.personal.recordatorios.ui.tasks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Task
import es.personal.recordatorios.ui.theme.card

/** Fila de tarea: casilla, nombre (pulsar para editar) y deslizar a la izquierda para eliminar. */
@Composable
fun TaskRow(
    task: Task,
    isDragging: Boolean,
    isEditing: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val density = LocalDensity.current
    val currentOnDelete by rememberUpdatedState(onDelete)
    // `remember` y no `rememberSaveable`: si se deshace el borrado, la fila debe reaparecer en su sitio.
    val swipeState = remember {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) currentOnDelete()
                true
            },
            positionalThreshold = { it * 0.4f },
        )
    }

    // Alternativas a los gestos para lectores de pantalla.
    val deleteLabel = stringResource(R.string.action_delete_task)
    val upLabel = stringResource(R.string.action_move_up)
    val downLabel = stringResource(R.string.action_move_down)
    fun action(label: String, block: () -> Unit) = CustomAccessibilityAction(label) {
        block()
        true
    }
    val actions = listOfNotNull(
        action(deleteLabel, onDelete),
        onMoveUp?.let { action(upLabel, it) },
        onMoveDown?.let { action(downLabel, it) },
    )

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (swipeState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(scheme.errorContainer, shape)
                        .padding(end = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = scheme.onErrorContainer)
                }
            }
        },
    ) {
        val container by animateColorAsState(
            if (task.isCompleted) scheme.background else scheme.card,
            label = "container",
        )
        val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "elevation")
        Surface(
            color = container,
            shape = shape,
            shadowElevation = elevation,
            border = if (isEditing) BorderStroke(2.dp, scheme.primary) else null,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClickLabel = stringResource(R.string.action_edit), onClick = onClick)
                    .semantics { customActions = actions }
                    .padding(start = 6.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskCheckbox(checked = task.isCompleted, onCheckedChange = onToggle, label = task.title)
                StrikethroughText(
                    text = task.title,
                    struck = task.isCompleted,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 12.dp),
                )
            }
        }
    }
}

/** Texto cuyo tachado se traza de izquierda a derecha, línea a línea. */
@Composable
private fun StrikethroughText(text: String, struck: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val progress = animateFloatAsState(if (struck) 1f else 0f, tween(280), label = "strike")
    val color by animateColorAsState(if (struck) scheme.onSurfaceVariant else scheme.onSurface, label = "text")
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            drawContent()
            val result = layout ?: return@drawWithContent
            val visible = progress.value * result.lineCount
            for (line in 0 until result.lineCount) {
                val amount = (visible - line).coerceIn(0f, 1f)
                if (amount == 0f) break
                val left = result.getLineLeft(line)
                val y = (result.getLineTop(line) + result.getLineBottom(line)) / 2 + 1.dp.toPx()
                drawLine(
                    color = color,
                    start = Offset(left, y),
                    end = Offset(left + (result.getLineRight(line) - left) * amount, y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        },
    )
}
