package es.personal.recordatorios.ui.list

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.R
import es.personal.recordatorios.data.Reminder
import es.personal.recordatorios.data.ReminderStatus
import es.personal.recordatorios.data.toSchedule
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.components.IconLabel
import es.personal.recordatorios.ui.components.PermissionWarningCard
import es.personal.recordatorios.ui.components.SectionHeader
import es.personal.recordatorios.ui.components.StatusBadge
import es.personal.recordatorios.ui.format.ReminderFormatter

@OptIn(ExperimentalMaterial3Api::class)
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

    // Los permisos pueden cambiar desde los ajustes del sistema: se revisan al volver a la app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermissions() }

    // Android 13+: se solicita el permiso de notificaciones la primera vez que se abre la pantalla.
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

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddReminder,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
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
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.padding(top = 64.dp))
                else -> LazyColumn(
                    // Ancho máximo para que en tablets o en horizontal no se estiren las tarjetas.
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "permissions") {
                        AnimatedVisibility(visible = permissions.hasCriticalIssues) {
                            PermissionWarningCard(onFix = onOpenSettings, modifier = Modifier.padding(bottom = 8.dp))
                        }
                    }
                    if (state.isEmpty) {
                        item(key = "empty") { EmptyState(Modifier.animateItem()) }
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

@Composable
private fun ReminderCard(
    item: ReminderListItem,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reminder = item.reminder
    val muted = item.status != ReminderStatus.PENDING
    val containerColor = if (muted) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .alpha(if (muted) 0.72f else 1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                val whenText = when {
                    item.nextAt != null -> ReminderFormatter.dateTime(context, item.nextAt)
                    else -> reminder.lastTriggeredAt?.let { ReminderFormatter.dateTime(context, it) }
                        ?: ReminderFormatter.dateTime(context, reminder.startDate.atTime(reminder.time))
                }
                IconLabel(R.drawable.ic_schedule, whenText)
                IconLabel(R.drawable.ic_repeat, ReminderFormatter.repeatDescription(context, reminder.toSchedule()))
                StatusLine(item)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (item.status == ReminderStatus.COMPLETED) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.status_completed),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(12.dp),
                    )
                } else {
                    val switchDescription = stringResource(R.string.cd_toggle_reminder, reminder.title)
                    Switch(
                        checked = reminder.enabled,
                        onCheckedChange = onToggle,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .semantics { contentDescription = switchDescription },
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_reminder, reminder.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Distingue visualmente pospuestos, desactivados y completados. */
@Composable
private fun StatusLine(item: ReminderListItem) {
    val scheme = MaterialTheme.colorScheme
    val badgeModifier = Modifier.padding(top = 4.dp)
    when (item.status) {
        ReminderStatus.PENDING -> item.reminder.snoozedUntil?.let { until ->
            StatusBadge(
                stringResource(R.string.status_snoozed_until, ReminderFormatter.time(until)),
                scheme.tertiaryContainer,
                scheme.onTertiaryContainer,
                badgeModifier,
            )
        }
        ReminderStatus.DISABLED -> StatusBadge(
            stringResource(R.string.status_disabled),
            scheme.surfaceVariant,
            scheme.onSurfaceVariant,
            badgeModifier,
        )
        ReminderStatus.COMPLETED -> StatusBadge(
            stringResource(R.string.status_completed),
            scheme.secondaryContainer,
            scheme.onSecondaryContainer,
            badgeModifier,
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 72.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(112.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_notification),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(56.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.empty_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DeleteReminderDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
        title = { Text(stringResource(R.string.delete_dialog_title)) },
        text = { Text(stringResource(R.string.delete_dialog_text, title)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
