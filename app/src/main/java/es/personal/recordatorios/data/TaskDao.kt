package es.personal.recordatorios.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY position, id")
    fun observeAll(): Flow<List<Task>>

    /** Añade la tarea al final. Calcula la posición en la misma sentencia para que sea atómico. */
    @Query(
        "INSERT INTO tasks (title, position, createdAt) " +
            "SELECT :title, COALESCE(MAX(position), -1) + 1, :createdAt FROM tasks",
    )
    suspend fun append(title: String, createdAt: Long): Long

    /** Restaura tareas borradas conservando su identificador y su posición. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(tasks: List<Task>)

    @Query("UPDATE tasks SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE tasks SET completedAt = :completedAt WHERE id = :id")
    suspend fun setCompletedAt(id: Long, completedAt: Long?)

    @Query("UPDATE tasks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    /** Devuelve el número de filas borradas (0 si ya no existía). */
    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT * FROM tasks WHERE completedAt IS NOT NULL")
    suspend fun getCompleted(): List<Task>

    @Query("DELETE FROM tasks WHERE completedAt IS NOT NULL")
    suspend fun deleteCompleted()

    @Transaction
    suspend fun reorder(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id -> setPosition(id, index) }
    }

    /** Borra las completadas y devuelve las borradas, para poder deshacer la operación. */
    @Transaction
    suspend fun takeCompleted(): List<Task> {
        val completed = getCompleted()
        deleteCompleted()
        return completed
    }
}
