package es.personal.recordatorios.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.R
import es.personal.recordatorios.ui.theme.Amber
import es.personal.recordatorios.ui.theme.card

@Composable
fun EmptyState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    illustration: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        illustration()
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Dos tarjetas de tarea superpuestas; la de delante, completada. */
@Composable
fun TasksIllustration(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.size(width = 190.dp, height = 132.dp)) {
        rotate(-7f) { taskCard(Offset(14.dp.toPx(), 18.dp.toPx()), scheme.primaryContainer, scheme.primary, scheme.primary, null) }
        rotate(4f) {
            taskCard(Offset(22.dp.toPx(), 62.dp.toPx()), scheme.card, scheme.outlineVariant, Amber, Color(0xFF2B1900))
        }
    }
}

private fun DrawScope.taskCard(topLeft: Offset, container: Color, line: Color, circle: Color, check: Color?) {
    val height = 52.dp.toPx()
    drawRoundRect(container, topLeft, Size(150.dp.toPx(), height), CornerRadius(18.dp.toPx()))
    val center = topLeft + Offset(27.dp.toPx(), height / 2)
    val stroke = 2.5.dp.toPx()
    if (check == null) {
        drawCircle(circle, 10.dp.toPx(), center, style = Stroke(stroke))
    } else {
        drawCircle(circle, 12.dp.toPx(), center)
        val corner = center + Offset(-1.dp.toPx(), 4.dp.toPx())
        drawLine(check, center + Offset(-5.dp.toPx(), 0f), corner, stroke, StrokeCap.Round)
        drawLine(check, corner, center + Offset(5.5.dp.toPx(), -4.dp.toPx()), stroke, StrokeCap.Round)
    }
    drawLine(
        line.copy(alpha = if (check == null) 0.45f else 1f),
        topLeft + Offset(52.dp.toPx(), height / 2),
        topLeft + Offset((if (check == null) 112 else 126).dp.toPx(), height / 2),
        6.dp.toPx(),
        StrokeCap.Round,
    )
}

/** Campana sobre un disco con ondas a los lados. */
@Composable
fun RemindersIllustration(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.size(width = 190.dp, height = 132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(scheme.tertiaryContainer, 50.dp.toPx())
            listOf(66, 82).forEachIndexed { index, radius ->
                val r = radius.dp.toPx()
                val color = Amber.copy(alpha = if (index == 0) 0.7f else 0.3f)
                listOf(-24f, 156f).forEach { start ->
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = center - Offset(r, r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
        Icon(
            painterResource(R.drawable.ic_notification),
            contentDescription = null,
            tint = scheme.onTertiaryContainer,
            modifier = Modifier.size(52.dp),
        )
    }
}
