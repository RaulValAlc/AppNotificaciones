package es.personal.recordatorios.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Tarea pendiente sin fecha ni avisos. Es independiente de los recordatorios. */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Orden manual. Se conserva al completarla, para que al recuperarla vuelva cerca de su sitio. */
    val position: Int,
    /** Instante (epoch ms) en que se completó; `null` si sigue pendiente. */
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isCompleted: Boolean get() = completedAt != null

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
