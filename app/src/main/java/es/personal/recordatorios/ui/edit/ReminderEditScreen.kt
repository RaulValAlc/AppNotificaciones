package es.personal.recordatorios.ui.edit

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.R
import es.personal.recordatorios.domain.RepeatType
import es.personal.recordatorios.domain.ValidationError
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.components.SectionHeader
import es.personal.recordatorios.ui.components.pressScale
import es.personal.recordatorios.ui.format.ReminderFormatter
import es.personal.recordatorios.ui.theme.card
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditScreen(
    onDone: () -> Unit,
    viewModel: ReminderEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditEvent.Finished -> {
                    // Toast: el mensaje sigue visible después de volver a la lista.
                    Toast.makeText(context, event.messageRes, Toast.LENGTH_LONG).show()
                    onDone()
                }
                is EditEvent.Error -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }

    val background = MaterialTheme.colorScheme.background
    Scaffold(
        containerColor = background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
                title = {
                    Text(stringResource(if (state.isNew) R.string.edit_title_new else R.string.edit_title_existing))
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = background) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val interaction = remember { MutableInteractionSource() }
                    Button(
                        onClick = viewModel::save,
                        interactionSource = interaction,
                        enabled = !state.isSaving && !state.isLoading,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .height(56.dp)
                            .pressScale(interaction),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            return@Scaffold
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            EditForm(
                state = state,
                viewModel = viewModel,
                onPickDate = { showDatePicker = true },
                onPickTime = { showTimePicker = true },
            )
        }
    }

    if (showDatePicker) {
        ReminderDatePickerDialog(
            initial = state.date,
            onConfirm = {
                viewModel.onDateChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        ReminderTimePickerDialog(
            initial = state.time,
            onConfirm = {
                viewModel.onTimeChange(it)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = { Text(stringResource(R.string.delete_dialog_text, state.title)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditForm(
    state: ReminderEditUiState,
    viewModel: ReminderEditViewModel,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
) {
    val context = LocalContext.current
    val errors = state.errors
    val titleError = state.showAllErrors && ValidationError.EMPTY_TITLE in errors

    Column(
        Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .animateContentSize(),
    ) {
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::onTitleChange,
            label = { Text(stringResource(R.string.field_title)) },
            isError = titleError,
            supportingText = if (titleError) {
                { Text(stringResource(R.string.error_empty_title)) }
            } else {
                null
            },
            textStyle = MaterialTheme.typography.titleLarge,
            shape = MaterialTheme.shapes.medium,
            colors = fieldColors(),
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::onDescriptionChange,
            label = { Text(stringResource(R.string.field_description)) },
            shape = MaterialTheme.shapes.medium,
            colors = fieldColors(),
            maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionHeader(stringResource(R.string.section_when))
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PickerTile(
                label = stringResource(R.string.field_time),
                onClick = onPickTime,
                modifier = Modifier.weight(0.46f),
            ) {
                Text(
                    ReminderFormatter.time(state.time),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                )
            }
            PickerTile(
                label = stringResource(
                    if (state.repeatType == RepeatType.ONCE) R.string.field_date else R.string.field_start_date,
                ),
                onClick = onPickDate,
                modifier = Modifier.weight(0.54f),
            ) {
                Text(ReminderFormatter.longDate(state.date), style = MaterialTheme.typography.titleMedium)
            }
        }

        SectionHeader(stringResource(R.string.section_repeat))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RepeatType.entries.forEach { type ->
                val selected = state.repeatType == type
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.onRepeatTypeChange(type) },
                    label = { Text(ReminderFormatter.repeatTypeLabel(context, type)) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else {
                        null
                    },
                )
            }
        }
        AnimatedVisibility(visible = state.repeatType == RepeatType.CUSTOM_DAYS) {
            WeekDaySelector(
                selected = state.weekDays,
                onToggle = viewModel::onWeekDayToggle,
                showError = ValidationError.NO_WEEK_DAYS in errors,
            )
        }
        // En el resto de casos la opción elegida ya lo dice todo.
        if (state.repeatType in setOf(RepeatType.WEEKLY, RepeatType.MONTHLY, RepeatType.YEARLY)) {
            Text(
                ReminderFormatter.repeatDescription(context, state.schedule) +
                    if (state.repeatType == RepeatType.MONTHLY && state.date.dayOfMonth > 28) {
                        context.getString(R.string.repeat_monthly_short_months_hint)
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }

        SectionHeader(stringResource(R.string.section_status))
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.card),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.field_enabled),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = state.enabled, onCheckedChange = viewModel::onEnabledChange)
            }
        }

        Spacer(Modifier.height(16.dp))
        NextOccurrencePreview(state)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NextOccurrencePreview(state: ReminderEditUiState) {
    val context = LocalContext.current
    val errors = state.errors
    val (text, isError) = when {
        ValidationError.DATE_IN_PAST in errors -> stringResource(R.string.error_date_in_past) to true
        ValidationError.NO_WEEK_DAYS in errors -> stringResource(R.string.error_no_week_days) to true
        !state.enabled -> stringResource(R.string.preview_disabled) to false
        else -> {
            val next = state.nextOccurrence
            if (next != null) {
                stringResource(R.string.preview_next, ReminderFormatter.dateTime(context, next)) to false
            } else {
                stringResource(R.string.error_date_in_past) to true
            }
        }
    }
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) scheme.errorContainer else scheme.secondaryContainer,
            contentColor = if (isError) scheme.onErrorContainer else scheme.onSecondaryContainer,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (isError) R.drawable.ic_warning else R.drawable.ic_notification),
                contentDescription = null,
            )
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Ficha pulsable que abre un selector (hora o fecha). */
@Composable
private fun PickerTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.card,
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 104.dp)
            .pressScale(interaction),
    ) {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            value()
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.card,
    unfocusedContainerColor = MaterialTheme.colorScheme.card,
    errorContainerColor = MaterialTheme.colorScheme.card,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun WeekDaySelector(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, showError: Boolean) {
    val context = LocalContext.current
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DayOfWeek.entries.forEach { day ->
                val isSelected = day in selected
                val scheme = MaterialTheme.colorScheme
                val interaction = remember { MutableInteractionSource() }
                val container by animateColorAsState(if (isSelected) scheme.primary else scheme.card, label = "day")
                val dayName = ReminderFormatter.dayName(day)
                val stateText = stringResource(if (isSelected) R.string.cd_selected else R.string.cd_not_selected)
                Surface(
                    onClick = { onToggle(day) },
                    shape = CircleShape,
                    interactionSource = interaction,
                    color = container,
                    contentColor = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(42.dp)
                        .pressScale(interaction, 0.88f)
                        .semantics {
                            role = Role.Checkbox
                            contentDescription = dayName
                            stateDescription = stateText
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(ReminderFormatter.dayInitial(context, day), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        if (showError) {
            Text(
                stringResource(R.string.error_no_week_days),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDatePickerDialog(initial: LocalDate, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = remember { LocalDate.now() }
    // El DatePicker trabaja con milisegundos UTC a medianoche.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)

            override fun isSelectableYear(year: Int): Boolean = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onConfirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    } ?: onDismiss()
                },
            ) { Text(stringResource(R.string.action_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(initial: LocalTime, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.field_time)) },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.action_accept))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
