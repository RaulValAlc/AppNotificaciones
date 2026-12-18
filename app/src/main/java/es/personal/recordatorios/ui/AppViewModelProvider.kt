package es.personal.recordatorios.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.personal.recordatorios.AppContainer
import es.personal.recordatorios.RecordatoriosApp
import es.personal.recordatorios.ui.edit.ReminderEditViewModel
import es.personal.recordatorios.ui.list.ReminderListViewModel
import es.personal.recordatorios.ui.settings.SettingsViewModel
import es.personal.recordatorios.ui.tasks.TaskListViewModel

/** Fábrica de ViewModels con las dependencias del [AppContainer]. */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { TaskListViewModel(container().taskRepository) }
        initializer {
            val c = container()
            ReminderListViewModel(c.repository, c.reminderManager, c.permissionChecker)
        }
        initializer {
            val c = container()
            ReminderEditViewModel(createSavedStateHandle(), c.repository, c.reminderManager)
        }
        initializer {
            val c = container()
            SettingsViewModel(c.reminderManager, c.permissionChecker)
        }
    }

    private fun CreationExtras.container(): AppContainer =
        (this[APPLICATION_KEY] as RecordatoriosApp).container
}
