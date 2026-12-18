package es.personal.recordatorios.ui.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.ui.components.pressScale
import es.personal.recordatorios.ui.theme.Amber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SPARKS = 8

/** Casilla circular: al marcarla se rellena, se traza la marca y salen unos destellos. */
@Composable
fun TaskCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val fill = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "fill",
    )
    val mark = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(if (checked) 220 else 100, if (checked) 80 else 0, FastOutSlowInEasing),
        label = "mark",
    )
    val sparks = remember { Animatable(1f) }
    var wasChecked by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        // Solo al marcarla, no al mostrar en pantalla una tarea que ya estaba completada.
        val justChecked = checked && !wasChecked
        wasChecked = checked
        if (justChecked) {
            sparks.snapTo(0f)
            sparks.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
        } else {
            sparks.snapTo(1f)
        }
    }

    Canvas(
        modifier
            .size(48.dp)
            .pressScale(interaction, pressedScale = 0.85f)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = ripple(bounded = false, radius = 22.dp),
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .semantics { contentDescription = label },
    ) {
        val radius = 12.dp.toPx()
        val stroke = 2.dp.toPx()
        val progress = fill.value
        drawCircle(
            color = lerp(scheme.outline, scheme.primary, progress.coerceIn(0f, 1f)),
            radius = radius - stroke / 2,
            style = Stroke(stroke),
        )
        if (progress > 0f) drawCircle(scheme.primary, radius * progress)

        val drawn = mark.value
        if (drawn > 0f) {
            val start = center + Offset(-5.dp.toPx(), 0.3.dp.toPx())
            val corner = center + Offset(-1.4.dp.toPx(), 4.dp.toPx())
            val end = center + Offset(5.4.dp.toPx(), -3.8.dp.toPx())
            val width = 2.4.dp.toPx()
            val shortStroke = (drawn / 0.4f).coerceAtMost(1f)
            drawLine(scheme.onPrimary, start, start + (corner - start) * shortStroke, width, StrokeCap.Round)
            if (drawn > 0.4f) {
                val longStroke = (drawn - 0.4f) / 0.6f
                drawLine(scheme.onPrimary, corner, corner + (end - corner) * longStroke, width, StrokeCap.Round)
            }
        }

        val burst = sparks.value
        if (burst < 1f) {
            val distance = radius + 11.dp.toPx() * burst
            repeat(SPARKS) { i ->
                val angle = 2 * PI * i / SPARKS
                drawCircle(
                    color = if (i % 2 == 0) Amber else scheme.primary,
                    radius = 2.2.dp.toPx() * (1f - burst),
                    center = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * distance,
                )
            }
        }
    }
}
