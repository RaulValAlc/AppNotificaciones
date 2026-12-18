package es.personal.recordatorios.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.personal.recordatorios.ui.edit.ReminderEditScreen
import es.personal.recordatorios.ui.home.HomeScreen
import es.personal.recordatorios.ui.home.HomeTab
import es.personal.recordatorios.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.StateFlow

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ARG_REMINDER_ID = "reminderId"
    const val EDIT = "edit?$ARG_REMINDER_ID={$ARG_REMINDER_ID}"
    const val NEW_REMINDER_ID = -1L

    fun edit(reminderId: Long = NEW_REMINDER_ID) = "edit?$ARG_REMINDER_ID=$reminderId"
}

@Composable
fun AppNavHost(
    reminderToOpen: StateFlow<Long?>,
    onReminderOpened: () -> Unit,
) {
    val navController = rememberNavController()
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.TASKS) }
    val pendingReminder by reminderToOpen.collectAsState()

    // Apertura desde una notificación: se muestra el recordatorio sobre su lista.
    LaunchedEffect(pendingReminder) {
        val id = pendingReminder ?: return@LaunchedEffect
        selectedTab = HomeTab.REMINDERS
        navController.navigate(Routes.edit(id)) {
            popUpTo(Routes.HOME)
            launchSingleTop = true
        }
        onReminderOpened()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn() + slideInHorizontally { it / 8 } },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() + slideOutHorizontally { it / 8 } },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onAddReminder = { navController.navigate(Routes.edit()) },
                onEditReminder = { id -> navController.navigate(Routes.edit(id)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = Routes.EDIT,
            arguments = listOf(
                navArgument(Routes.ARG_REMINDER_ID) {
                    type = NavType.LongType
                    defaultValue = Routes.NEW_REMINDER_ID
                },
            ),
        ) {
            ReminderEditScreen(onDone = { navController.popIfNotRoot() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popIfNotRoot() })
        }
    }
}

/** Evita dejar la pila vacía si se pulsa "atrás" dos veces muy rápido. */
private fun NavHostController.popIfNotRoot() {
    if (previousBackStackEntry != null) popBackStack()
}
