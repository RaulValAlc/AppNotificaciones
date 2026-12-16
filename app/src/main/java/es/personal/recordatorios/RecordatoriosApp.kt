package es.personal.recordatorios

import android.app.Application

class RecordatoriosApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Crear un canal existente no tiene efecto, así que es seguro hacerlo en cada arranque.
        container.notifier.createChannel()
    }
}
