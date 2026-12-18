package es.personal.recordatorios.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.BuildConfigInfo
import es.personal.recordatorios.R
import es.personal.recordatorios.system.SystemSettings
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.components.SectionHeader
import es.personal.recordatorios.ui.components.StatusBadge
import es.personal.recordatorios.ui.theme.card

private enum class CheckStatus { OK, MISSING, MANUAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(context.getString(message.res, *message.args.toTypedArray()))
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refresh()
        // Si el sistema ya no muestra el diálogo (denegado varias veces), se abren los ajustes.
        if (!granted) SystemSettings.openNotificationSettings(context)
    }

    val background = MaterialTheme.colorScheme.background
    Scaffold(
        containerColor = background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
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
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionHeader(stringResource(R.string.settings_section_permissions))
                PermissionRow(
                    icon = R.drawable.ic_notification,
                    title = stringResource(R.string.perm_notifications_title),
                    description = stringResource(R.string.perm_notifications_text),
                    status = if (permissions.notificationsEnabled) CheckStatus.OK else CheckStatus.MISSING,
                    actionLabel = stringResource(R.string.action_enable),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !permissions.notificationPermissionGranted
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            SystemSettings.openNotificationSettings(context)
                        }
                    },
                )
                PermissionRow(
                    icon = R.drawable.ic_alarm,
                    title = stringResource(R.string.perm_exact_title),
                    description = stringResource(R.string.perm_exact_text),
                    status = if (permissions.exactAlarmsAllowed) CheckStatus.OK else CheckStatus.MISSING,
                    actionLabel = stringResource(R.string.action_allow),
                    onAction = { SystemSettings.openExactAlarmSettings(context) },
                )
                PermissionRow(
                    icon = R.drawable.ic_battery,
                    title = stringResource(R.string.perm_battery_title),
                    description = stringResource(R.string.perm_battery_text),
                    status = if (permissions.ignoringBatteryOptimizations) CheckStatus.OK else CheckStatus.MISSING,
                    actionLabel = stringResource(R.string.action_configure),
                    onAction = { SystemSettings.requestIgnoreBatteryOptimizations(context) },
                )
                if (permissions.isXiaomiFamily) {
                    PermissionRow(
                        icon = R.drawable.ic_power,
                        title = stringResource(R.string.perm_autostart_title),
                        description = stringResource(R.string.perm_autostart_text),
                        status = CheckStatus.MANUAL,
                        actionLabel = stringResource(R.string.action_open_settings),
                        onAction = { SystemSettings.openXiaomiAutostart(context) },
                    )
                    PermissionRow(
                        icon = R.drawable.ic_battery,
                        title = stringResource(R.string.perm_xiaomi_battery_title),
                        description = stringResource(R.string.perm_xiaomi_battery_text),
                        status = CheckStatus.MANUAL,
                        actionLabel = stringResource(R.string.action_open_settings),
                        onAction = { SystemSettings.openXiaomiBatterySaver(context) },
                    )
                }

                SectionHeader(stringResource(R.string.settings_section_test))
                InfoCard {
                    Text(stringResource(R.string.test_text), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    val testTitle = stringResource(R.string.test_reminder_title)
                    val testDescription = stringResource(R.string.test_reminder_description)
                    FilledTonalButton(onClick = { viewModel.createTestReminder(testTitle, testDescription) }) {
                        Text(stringResource(R.string.action_create_test))
                    }
                }

                SectionHeader(stringResource(R.string.settings_section_help))
                ExpandableCard(stringResource(R.string.settings_section_hyperos)) {
                    Text(stringResource(R.string.hyperos_intro), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    stringArrayResource(R.array.hyperos_steps).forEachIndexed { index, step ->
                        Row(Modifier.padding(vertical = 6.dp)) {
                            Text(
                                "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(24.dp),
                            )
                            Text(step, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { SystemSettings.openAppDetails(context) }) {
                        Text(stringResource(R.string.action_open_app_info))
                    }
                }

                ExpandableCard(stringResource(R.string.settings_section_limits)) {
                    stringArrayResource(R.array.limitations).forEachIndexed { index, text ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Text(
                    stringResource(R.string.settings_version, BuildConfigInfo.versionName(context)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    status: CheckStatus,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (statusText, container, content) = when (status) {
        CheckStatus.OK -> Triple(stringResource(R.string.status_ok), scheme.secondaryContainer, scheme.onSecondaryContainer)
        CheckStatus.MISSING -> Triple(stringResource(R.string.status_missing), scheme.errorContainer, scheme.onErrorContainer)
        CheckStatus.MANUAL -> Triple(stringResource(R.string.status_manual), scheme.tertiaryContainer, scheme.onTertiaryContainer)
    }
    InfoCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(painterResource(icon), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    StatusBadge(statusText, container, content)
                }
                // Si ya está concedido no hace falta explicar para qué sirve.
                if (status != CheckStatus.OK) {
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    FilledTonalButton(onClick = onAction) { Text(actionLabel) }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

/** Tarjeta plegada por defecto: deja los textos largos de ayuda a un toque, sin recargar la pantalla. */
@Composable
private fun ExpandableCard(title: String, content: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    val stateText = stringResource(if (expanded) R.string.cd_expanded else R.string.cd_collapsed)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = stateText }
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = rotation },
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) { content() }
        }
    }
}
