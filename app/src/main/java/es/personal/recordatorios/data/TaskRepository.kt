package es.personal.recordatorios.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val dao: TaskDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<Task>> = dao.observeAll()

    /** Añade una tarea al final de la lista. Devuelve `false` si el nombre está vacío. */
    suspend fun add(title: String): Boolean {
        val clean = normalizeTitle(title)
        if (clean.isEmpty()) return false
        dao.append(clean, nowMillis())
        return true
    }

    /** Cambia el nombre. Un nombre vacío se ignora para no dejar tareas en blanco. */
    suspend fun rename(id: Long, title: String): Boolean {
        val clean = normalizeTitle(title)
        if (clean.isEmpty()) return false
        dao.rename(id, clean)
        return true
    }

    suspend fun setCompleted(id: Long, completed: Boolean) =
        dao.setCompletedAt(id, if (completed) nowMillis() else null)

    /** Devuelve `false` si la tarea ya no existía. */
    suspend fun delete(id: Long): Boolean = dao.deleteById(id) > 0

    /** Elimina todas las completadas y las devuelve para poder deshacerlo. */
    suspend fun deleteCompleted(): List<Task> = dao.takeCompleted()

    suspend fun restore(tasks: List<Task>) = dao.restore(tasks)

    /** Guarda el orden indicado (de arriba abajo). */
    suspend fun reorder(orderedIds: List<Long>) = dao.reorder(orderedIds)

    companion object {
        private val whitespace = Regex("\\s+")

        /** Una sola línea, sin espacios sobrantes y con longitud limitada. */
        fun normalizeTitle(title: String): String =
            title.replace(whitespace, " ").trim().take(Task.MAX_TITLE_LENGTH).trimEnd()
    }
}
