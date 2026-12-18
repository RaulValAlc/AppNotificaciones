package es.personal.recordatorios.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import es.personal.recordatorios.R
import es.personal.recordatorios.ui.components.pressScale

enum class HomeTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    TASKS(R.string.tab_tasks, R.drawable.ic_tasks),
    REMINDERS(R.string.tab_reminders, R.drawable.ic_notification),
}

/** Barra inferior en forma de cápsula, con un indicador que se desliza hasta el apartado elegido. */
@Composable
fun HomeBottomBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    pendingTasks: Int,
    showPermissionIssue: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val position = animateFloatAsState(
        targetValue = selectedTab.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "indicator",
    )
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .height(64.dp)
                .background(scheme.surfaceContainerHigh, CircleShape)
                .padding(6.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(1f / HomeTab.entries.size)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = position.value * size.width * direction }
                    .background(scheme.primary, CircleShape),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                HomeTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    TabItem(
                        tab = tab,
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        status = when {
                            tab == HomeTab.TASKS && pendingTasks > 0 ->
                                pluralStringResource(R.plurals.tasks_pending_count, pendingTasks, pendingTasks)
                            tab == HomeTab.REMINDERS && showPermissionIssue ->
                                stringResource(R.string.cd_permissions_issue)
                            else -> null
                        },
                    ) {
                        when {
                            // La cifra ya encabeza la pantalla de tareas: aquí solo se muestra desde la otra.
                            tab == HomeTab.TASKS && !selected && pendingTasks > 0 ->
                                Badge(containerColor = scheme.primary, contentColor = scheme.onPrimary) {
                                    Text(if (pendingTasks > 99) "99+" else pendingTasks.toString())
                                }
                            tab == HomeTab.REMINDERS && showPermissionIssue -> Badge()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(
    tab: HomeTab,
    selected: Boolean,
    onClick: () -> Unit,
    status: String?,
    badge: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val color by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "tab")
    Row(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { if (status != null) stateDescription = status }
            .pressScale(interaction, 0.94f),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgedBox(badge = { badge() }) {
            Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Text(
            stringResource(tab.label),
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
