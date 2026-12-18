package es.personal.recordatorios.ui.list

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderStatus
import es.personal.recordatorios.data.toSchedule
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.components.EmptyState
import es.personal.recordatorios.ui.components.IconLabel
import es.personal.recordatorios.ui.components.PermissionWarningCard
import es.personal.recordatorios.ui.components.RemindersIllustration
import es.personal.recordatorios.ui.components.ScreenHeader
import es.personal.recordatorios.ui.components.SectionHeader
import es.personal.recordatorios.ui.components.StatusBadge
import es.personal.recordatorios.ui.components.pressScale
import es.personal.recordatorios.ui.format.ReminderFormatter
import es.personal.recordatorios.ui.theme.card
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun ReminderListScreen(
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReminderListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var reminderToDelete by remember { mutableStateOf<Reminder?>(null) }

    // Android 13+: se solicita el permiso de notificaciones la primera vez que se abre este apartado.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissions.notificationPermissionGranted && !notificationPermissionAsked
        ) {
            notificationPermissionAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            val interaction = remember { MutableInteractionSource() }
            ExtendedFloatingActionButton(
                onClick = onAddReminder,
                interactionSource = interaction,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                elevation = FloatingActionButtonDefaults.elevation(2.dp, 0.dp, 2.dp, 3.dp),
                modifier = Modifier.pressScale(interaction, 0.94f),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_reminder)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!state.isLoading) {
                LazyColumn(
                    // Ancho máximo para que en tablets o en horizontal no se estiren las tarjetas.
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "header") {
                        val count = state.pending.size
                        ScreenHeader(
                            count = count,
                            countLabel = pluralStringResource(R.plurals.reminders_active_label, count),
                            title = stringResource(R.string.tab_reminders),
                            countColor = MaterialTheme.colorScheme.tertiary,
                        ) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.settings_title),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (permissions.hasCriticalIssues) {
                        item(key = "permissions") {
                            PermissionWarningCard(onFix = onOpenSettings, modifier = Modifier.animateItem())
                        }
                    }
                    if (state.isEmpty) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.empty_title),
                                text = stringResource(R.string.empty_text),
                                modifier = Modifier.animateItem(),
                            ) { RemindersIllustration() }
                        }
                    }
                    reminderSection(R.string.section_pending, state.pending, onEditReminder, viewModel::setEnabled) {
                        reminderToDelete = it
                    }
                    reminderSection(R.string.section_disabled, state.disabled, onEditReminder, viewModel::setEnabled) {
                        reminderToDelete = it
                    }
                    reminderSection(R.string.section_completed, state.completed, onEditReminder, viewModel::setEnabled) {
                        reminderToDelete = it
                    }
                }
            }
        }
    }

    reminderToDelete?.let { reminder ->
        DeleteReminderDialog(
            title = reminder.title,
            onConfirm = {
                viewModel.delete(reminder)
                reminderToDelete = null
            },
            onDismiss = { reminderToDelete = null },
        )
    }
}

private fun LazyListScope.reminderSection(
    titleRes: Int,
    items: List<ReminderListItem>,
    onEdit: (Long) -> Unit,
    onToggle: (Reminder, Boolean) -> Unit,
    onDelete: (Reminder) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "header_$titleRes") {
        SectionHeader(stringResource(titleRes), Modifier.animateItem())
    }
    items(items, key = { it.reminder.id }) { item ->
        ReminderCard(
            item = item,
            onClick = { onEdit(item.reminder.id) },
            onToggle = { onToggle(item.reminder, it) },
            onDelete = { onDelete(item.reminder) },
            modifier = Modifier.animateItem(),
        )
    }
}

/** Tarjeta con la hora como protagonista; debajo, el mensaje y la repetición. */
@Composable
private fun ReminderCard(
    item: ReminderListItem,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val reminder = item.reminder
    val active = item.status == ReminderStatus.PENDING
    val interaction = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (active) scheme.card else scheme.surfaceContainer, label = "container")
    val contentAlpha by animateFloatAsState(if (active) 1f else 0.75f, label = "alpha")
    // Próximo aviso o, si ya no quedan, el último que hubo.
    val shownAt = item.nextAt
        ?: reminder.lastTriggeredAt?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
        ?: reminder.startDate.atTime(reminder.time)

    Card(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.98f),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = scheme.onSurface),
    ) {
        Row(Modifier.padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 8.dp)) {
            Column(
                Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = contentAlpha },
            ) {
                Row {
                    Text(
                        ReminderFormatter.time(shownAt.toLocalTime()),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (active) scheme.tertiary else scheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        ReminderFormatter.relativeDate(context, shownAt.toLocalDate()),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (reminder.description.isNotBlank()) {
                    Text(
                        reminder.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (reminder.repeatType != RepeatType.ONCE) {
                    IconLabel(
                        R.drawable.ic_repeat,
                        ReminderFormatter.repeatDescription(context, reminder.toSchedule()),
                        Modifier.padding(top = 6.dp),
                    )
                }
                reminder.snoozedUntil?.takeIf { active }?.let { until ->
                    StatusBadge(
                        stringResource(R.string.status_snoozed_until, ReminderFormatter.time(until)),
                        scheme.tertiaryContainer,
                        scheme.onTertiaryContainer,
                        Modifier.padding(top = 8.dp),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (item.status == ReminderStatus.COMPLETED) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.status_completed),
                        tint = scheme.primary,
                        modifier = Modifier.padding(12.dp),
                    )
                } else {
                    val switchDescription = stringResource(R.string.cd_toggle_reminder, reminder.title)
                    Switch(
                        checked = reminder.enabled,
                        onCheckedChange = onToggle,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .semantics { contentDescription = switchDescription },
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.cd_delete_reminder, reminder.title),
                        tint = scheme.outline,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteReminderDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
        title = { Text(stringResource(R.string.delete_dialog_title)) },
        text = { Text(stringResource(R.string.delete_dialog_text, title)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
