package es.personal.recordatorios.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Cabecera de las pantallas principales: una cifra grande con su etiqueta en dos líneas
 * («3 / tareas pendientes») o, si [count] es 0, un título.
 */
@Composable
fun ScreenHeader(
    count: Int,
    countLabel: String,
    title: String,
    modifier: Modifier = Modifier,
    countColor: Color = MaterialTheme.colorScheme.primary,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically { if (up) it / 2 else -it / 2 } + fadeIn())
                        .togetherWith(slideOutVertically { if (up) -it / 2 else it / 2 } + fadeOut())
                        .using(SizeTransform(clip = false))
                },
                label = "count",
            ) { value ->
                if (value == 0) {
                    Text(title, style = MaterialTheme.typography.displaySmall)
                } else {
                    Text(value.toString(), style = MaterialTheme.typography.displayLarge, color = countColor)
                }
            }
            if (count > 0) {
                Spacer(Modifier.width(14.dp))
                Text(countLabel, style = MaterialTheme.typography.titleLarge)
            }
        }
        actions()
    }
}
