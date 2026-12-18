package es.personal.recordatorios.ui.tasks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Task
import es.personal.recordatorios.ui.components.pressScale
import es.personal.recordatorios.ui.theme.card

/**
 * Campo siempre visible para añadir tareas: escribir y pulsar Intro, sin diálogos. El teclado sigue
 * abierto para encadenar varias. El mismo campo sirve para editar ([isEditing]).
 */
@Composable
fun TaskComposer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    isEditing: Boolean,
    onSubmit: () -> Unit,
    onCancelEdit: () -> Unit,
    onDelete: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(
        if (focused || isEditing) scheme.primary else scheme.outlineVariant,
        label = "border",
    )
    val hint = stringResource(if (isEditing) R.string.task_edit_hint else R.string.task_add_hint)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = scheme.card,
        border = BorderStroke(1.5.dp, border),
    ) {
        Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = isEditing,
                transitionSpec = { (fadeIn() + scaleIn()).togetherWith(fadeOut() + scaleOut()) },
                label = "leading",
            ) { editing ->
                if (editing) {
                    IconButton(onClick = onCancelEdit, modifier = Modifier.size(52.dp)) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel_edit),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = scheme.primary)
                    }
                }
            }
            BasicTextField(
                value = value,
                onValueChange = { new ->
                    // Intro en un teclado físico, o en uno que no respeta la acción «Hecho»: equivale a enviar.
                    val isEnter = new.text.length == value.text.length + 1 &&
                        new.text.count { it == '\n' } == 1
                    if (isEnter) onSubmit() else onValueChange(new.toTaskTitle())
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                interactionSource = interaction,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = hint },
                decorationBox = { field ->
                    Box {
                        if (value.text.isEmpty()) {
                            Text(hint, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                        }
                        field()
                    }
                },
            )
            if (isEditing) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete_task),
                        tint = scheme.error,
                    )
                }
            }
            AnimatedVisibility(
                visible = value.text.isNotBlank(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                val buttonInteraction = remember { MutableInteractionSource() }
                FilledIconButton(
                    onClick = onSubmit,
                    interactionSource = buttonInteraction,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(44.dp)
                        .pressScale(buttonInteraction, 0.88f),
                ) {
                    if (isEditing) {
                        Icon(Icons.Rounded.Check, stringResource(R.string.action_save_task))
                    } else {
                        Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.action_add_task))
                    }
                }
            }
        }
    }
}

/** Una sola línea (los saltos, p. ej. al pegar, pasan a espacios) y longitud limitada. */
private fun TextFieldValue.toTaskTitle(): TextFieldValue {
    val clean = text.replace('\n', ' ').take(Task.MAX_TITLE_LENGTH)
    if (clean == text) return this
    return TextFieldValue(
        clean,
        TextRange(selection.start.coerceAtMost(clean.length), selection.end.coerceAtMost(clean.length)),
    )
}
