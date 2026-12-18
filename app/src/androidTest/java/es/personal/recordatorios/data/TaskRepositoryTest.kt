package es.personal.recordatorios.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Tareas sobre una base de datos Room real, en un archivo propio para no tocar los datos de la app. */
@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository

    private fun open() {
        db = AppDatabase.create(context, TEST_DB)
        repository = TaskRepository(db.taskDao())
    }

    private suspend fun tasks() = repository.observeAll().first()
    private suspend fun titles() = tasks().map { it.title }

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DB)
        open()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun add_appendsAtTheEnd_andRejectsBlank() = runBlocking {
        assertTrue(repository.add("  Pan \n integral "))
        assertTrue(repository.add("Leche"))
        assertFalse(repository.add("   "))
        assertEquals(listOf("Pan integral", "Leche"), titles())
        assertEquals(listOf(0, 1), tasks().map { it.position })
    }

    @Test
    fun rename_keepsTheRest_andIgnoresBlank() = runBlocking {
        repository.add("Pan")
        val before = tasks().single()
        assertTrue(repository.rename(before.id, "Pan de molde"))
        assertFalse(repository.rename(before.id, " "))
        assertEquals(before.copy(title = "Pan de molde"), tasks().single())
    }

    @Test
    fun complete_andRecover_returnsToItsPlace() = runBlocking {
        listOf("A", "B", "C").forEach { repository.add(it) }
        val b = tasks()[1]
        repository.setCompleted(b.id, true)
        assertTrue(tasks()[1].isCompleted)
        repository.setCompleted(b.id, false)
        assertNull(tasks()[1].completedAt)
        assertEquals(listOf("A", "B", "C"), titles())
    }

    @Test
    fun reorder_isPersisted() = runBlocking {
        listOf("A", "B", "C").forEach { repository.add(it) }
        val (a, b, c) = tasks().map { it.id }
        repository.reorder(listOf(c, a, b))
        assertEquals(listOf("C", "A", "B"), titles())
        repository.add("D")
        assertEquals(listOf("C", "A", "B", "D"), titles())
    }

    @Test
    fun delete_andRestore() = runBlocking {
        listOf("A", "B", "C").forEach { repository.add(it) }
        val b = tasks()[1]
        assertTrue(repository.delete(b.id))
        assertFalse(repository.delete(b.id))
        assertEquals(listOf("A", "C"), titles())
        repository.restore(listOf(b))
        assertEquals(b, tasks()[1])
    }

    @Test
    fun deleteCompleted_onlyRemovesCompleted_andReturnsThem() = runBlocking {
        listOf("A", "B", "C").forEach { repository.add(it) }
        val all = tasks()
        repository.setCompleted(all[0].id, true)
        repository.setCompleted(all[2].id, true)
        val deleted = repository.deleteCompleted()
        assertEquals(listOf("A", "C"), deleted.map { it.title }.sorted())
        assertEquals(listOf("B"), titles())
        repository.restore(deleted)
        assertEquals(listOf("A", "B", "C"), titles())
    }

    @Test
    fun data_survivesClosingTheDatabase() = runBlocking {
        listOf("A", "B").forEach { repository.add(it) }
        repository.setCompleted(tasks()[0].id, true)
        val before = tasks()
        db.close()
        open()
        assertEquals(before, tasks())
    }

    private companion object {
        const val TEST_DB = "tasks-test.db"
    }
}
