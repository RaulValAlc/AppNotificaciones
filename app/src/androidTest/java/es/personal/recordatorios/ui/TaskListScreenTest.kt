package es.personal.recordatorios.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.personal.recordatorios.data.AppDatabase
import es.personal.recordatorios.data.TaskRepository
import es.personal.recordatorios.ui.tasks.TaskListScreen
import es.personal.recordatorios.ui.tasks.TaskListViewModel
import es.personal.recordatorios.ui.theme.RecordatoriosTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pantalla de tareas completa con una base de datos en memoria. */
@RunWith(AndroidJUnit4::class)
class TaskListScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = TaskRepository(db.taskDao())
    }

    @After
    fun tearDown() = db.close()

    private fun show(vararg titles: String) {
        runBlocking { titles.forEach { repository.add(it) } }
        val viewModel = TaskListViewModel(repository)
        compose.setContent { RecordatoriosTheme { TaskListScreen(viewModel) } }
        titles.firstOrNull()?.let { waitForText(it) } ?: waitForText("Lista despejada")
    }

    private fun tasks() = runBlocking { repository.observeAll().first() }
    private fun titles() = tasks().map { it.title }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(text: String) = compose.waitUntil(5_000) { exists(hasText(text)) }
    private fun checkbox(title: String) = compose.onNode(isToggleable() and hasContentDescription(title))
    private fun row(title: String) = compose.onNode(hasText(title) and hasClickAction() and !isToggleable())
    private val input get() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText))

    @Test
    fun addsSeveralTasksWithTheKeyboardAction() {
        show()
        input.performClick()
        listOf("Comprar pan", "Llamar a Ana").forEach {
            input.performTextInput(it)
            input.performImeAction()
            waitForText(it)
        }
        compose.waitUntil(5_000) { titles() == listOf("Comprar pan", "Llamar a Ana") }
        waitForText("tareas\npendientes")
    }

    @Test
    fun physicalEnterAddsTheTask() {
        show()
        input.performClick()
        input.performTextInput("Comprar pan")
        input.performTextInput("\n")
        compose.waitUntil(5_000) { titles() == listOf("Comprar pan") }
    }

    @Test
    fun editsATask() {
        show("Comprar pan")
        row("Comprar pan").performClick()
        input.performTextReplacement("Comprar leche")
        compose.onNodeWithContentDescription("Guardar cambios").performClick()
        compose.waitUntil(5_000) { titles() == listOf("Comprar leche") }
        compose.waitUntil(5_000) { exists(hasContentDescription("Añadir una tarea")) }
    }

    @Test
    fun completesAndRecoversATask() {
        show("A", "B")
        checkbox("A").assertIsOff().performClick()
        waitForText("Completadas · 1")
        checkbox("A").assertIsOn()
        // Queda por debajo de las pendientes.
        assertTrue(top("A") > top("B"))
        checkbox("A").performClick()
        compose.waitUntil(5_000) { !exists(hasText("Completadas · 1")) }
        compose.waitUntil(5_000) { tasks().none { it.isCompleted } }
        compose.waitForIdle()
        assertTrue(top("A") < top("B"))
    }

    @Test
    fun swipeDeletes_andUndoRestores() {
        show("A", "B")
        row("A").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { titles() == listOf("B") }
        waitForText("Deshacer")
        compose.onNodeWithText("Deshacer").performClick()
        compose.waitUntil(5_000) { titles() == listOf("A", "B") }
        waitForText("A")
        checkbox("A").assertIsOff()
    }

    @Test
    fun clearsCompletedTasks() {
        show("A", "B")
        checkbox("A").performClick()
        waitForText("Completadas · 1")
        compose.onNodeWithText("Borrar todas").performClick()
        compose.waitUntil(5_000) { titles() == listOf("B") }
    }

    @Test
    fun longPressAndDrag_reorders() {
        show("A", "B", "C")
        val distance = top("C") - top("A")
        row("A").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(Offset(0f, distance / 20f)) }
            up()
        }
        compose.waitUntil(5_000) { titles() == listOf("B", "C", "A") }
        // Soltar no debe abrir la edición.
        assertTrue(exists(hasContentDescription("Añadir una tarea")))
    }

    /** Un tirón rápido (más que el umbral táctil en un solo evento) no debe convertirse en scroll. */
    @Test
    fun longPressAndFastDrag_reorders() {
        show(*Array(20) { "Tarea ${it + 1}" })
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        val distance = top("Tarea 4") - top("Tarea 1")
        row("Tarea 1").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, distance / 2f))
            moveBy(Offset(0f, distance / 2f))
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("Tarea 2", "Tarea 3", "Tarea 4", "Tarea 1", "Tarea 5"), titles().take(5))
    }

    @Test
    fun longPressWithoutMoving_doesNothing() {
        show("A", "B")
        row("A").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("A", "B"), titles())
        assertTrue(exists(hasContentDescription("Añadir una tarea")))
    }

    @Test
    fun screenReaderActions_moveAndDelete() {
        show("A", "B")
        assertEquals(listOf("Eliminar tarea", "Bajar"), actions("A").map { it.label })
        perform("A", "Bajar")
        compose.waitUntil(5_000) { titles() == listOf("B", "A") }
        perform("B", "Eliminar tarea")
        compose.waitUntil(5_000) { titles() == listOf("A") }
    }

    private fun perform(title: String, label: String) {
        val action = actions(title).first { it.label == label }.action
        compose.runOnUiThread { action() }
    }

    private fun actions(title: String) =
        row(title).fetchSemanticsNode().config[SemanticsActions.CustomActions]

    private fun top(title: String): Float =
        compose.onNode(isToggleable() and hasContentDescription(title)).fetchSemanticsNode().also {
            check(SemanticsProperties.ToggleableState in it.config)
        }.positionInRoot.y
}
