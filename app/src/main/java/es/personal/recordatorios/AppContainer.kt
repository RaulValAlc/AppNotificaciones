package es.personal.recordatorios

import android.content.Context
import es.personal.recordatorios.data.AppDatabase
import es.personal.recordatorios.data.ReminderRepository
import es.personal.recordatorios.data.TaskRepository
import es.personal.recordatorios.scheduling.AndroidAlarmScheduler
import es.personal.recordatorios.scheduling.ReminderManager
import es.personal.recordatorios.scheduling.ReminderNotifier
import es.personal.recordatorios.system.PermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Inyección de dependencias manual: suficiente para una app de este tamaño. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Ámbito de vida de la aplicación para trabajo que debe sobrevivir a pantallas y receptores. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.create(appContext) }
    val repository by lazy { ReminderRepository(database.reminderDao()) }
    val taskRepository by lazy { TaskRepository(database.taskDao()) }
    val alarmScheduler by lazy { AndroidAlarmScheduler(appContext) }
    val notifier by lazy { ReminderNotifier(appContext) }
    val reminderManager by lazy { ReminderManager(repository, alarmScheduler, notifier) }
    val permissionChecker by lazy { PermissionChecker(appContext, alarmScheduler) }
}
