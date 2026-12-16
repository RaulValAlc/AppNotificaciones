package es.personal.recordatorios.data

import kotlinx.coroutines.flow.Flow

/** Operaciones de persistencia que necesita la lógica de programación (permite usar dobles en tests). */
interface ReminderStore {
    suspend fun getAll(): List<Reminder>
    suspend fun get(id: Long): Reminder?
    suspend fun insert(reminder: Reminder): Long
    suspend fun update(reminder: Reminder)
    suspend fun delete(id: Long)
}

class ReminderRepository(private val dao: ReminderDao) : ReminderStore {
    fun observeAll(): Flow<List<Reminder>> = dao.observeAll()

    override suspend fun getAll(): List<Reminder> = dao.getAll()
    override suspend fun get(id: Long): Reminder? = dao.getById(id)
    override suspend fun insert(reminder: Reminder): Long = dao.insert(reminder)
    override suspend fun update(reminder: Reminder) = dao.update(reminder)
    override suspend fun delete(id: Long) = dao.deleteById(id)
}
