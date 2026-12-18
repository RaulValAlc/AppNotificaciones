package es.personal.recordatorios.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.personal.recordatorios.ui.AppViewModelProvider
import es.personal.recordatorios.ui.list.ReminderListScreen
import es.personal.recordatorios.ui.list.ReminderListViewModel
import es.personal.recordatorios.ui.tasks.TaskListScreen
import es.personal.recordatorios.ui.tasks.TaskListViewModel

/** Pantalla principal: los dos apartados y la barra de navegación inferior. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    tasksViewModel: TaskListViewModel = viewModel(factory = AppViewModelProvider.Factory),
    remindersViewModel: ReminderListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val tasks by tasksViewModel.uiState.collectAsStateWithLifecycle()
    val permissions by remindersViewModel.permissions.collectAsStateWithLifecycle()
    // Se mira el espacio que ocupa y no solo si está visible: un teclado flotante no debe ocultar la barra.
    val density = LocalDensity.current
    val keyboardOpen =
        WindowInsets.imeAnimationTarget.getBottom(density) > WindowInsets.navigationBars.getBottom(density)
    val stateHolder = rememberSaveableStateHolder()

    // Los permisos pueden cambiar desde los ajustes del sistema: se revisan al volver a la app, también
    // desde la pestaña de tareas, para avisar en la barra inferior si los recordatorios pueden fallar.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { remindersViewModel.refreshPermissions() }

    BackHandler(enabled = selectedTab != HomeTab.TASKS) { onSelectTab(HomeTab.TASKS) }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(200, delayMillis = 40)) + slideInHorizontally(tween(260)) { direction * it / 8 })
                        .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(260)) { -direction * it / 8 })
                },
                label = "tab",
                modifier = Modifier.weight(1f),
            ) { tab ->
                stateHolder.SaveableStateProvider(tab.name) {
                    when (tab) {
                        HomeTab.TASKS -> TaskListScreen(tasksViewModel)
                        HomeTab.REMINDERS -> ReminderListScreen(
                            onAddReminder = onAddReminder,
                            onEditReminder = onEditReminder,
                            onOpenSettings = onOpenSettings,
                            viewModel = remindersViewModel,
                        )
                    }
                }
            }
            // Con el teclado abierto se oculta para dejar sitio a la lista.
            AnimatedVisibility(
                visible = !keyboardOpen,
                enter = expandVertically(tween(180)) + fadeIn(),
                exit = shrinkVertically(tween(120)) + fadeOut(tween(80)),
            ) {
                HomeBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab,
                    pendingTasks = tasks.pendingCount,
                    showPermissionIssue = permissions.hasCriticalIssues,
                )
            }
        }
    }
}
