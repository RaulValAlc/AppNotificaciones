package es.personal.recordatorios.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.personal.recordatorios.domain.RepeatType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Actualización desde la base de datos de la app 1.0. Usa un archivo propio: no toca los datos reales. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrate1To2_keepsRemindersAndAddsTasks() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO reminders VALUES (7, 'Gimnasio', 'Llevar toalla', 20805, 68400, 'CUSTOM_DAYS', 17, 1, " +
                    "'2026-12-18T19:00', 1797620763692, 1797467760052, 1797467729218)",
            )
            db.execSQL(
                "INSERT INTO reminders VALUES (9, 'Dentista', '', 20804, 5760, 'ONCE', 0, 0, NULL, NULL, NULL, 1)",
            )
        }
        // Valida también que el esquema resultante es exactamente el de la versión 2.
        helper.runMigrationsAndValidate(TEST_DB, 2, true, *AppDatabase.MIGRATIONS).close()

        val db = AppDatabase.create(context, TEST_DB)
        try {
            runBlocking {
                assertEquals(
                    listOf(
                        Reminder(
                            id = 7,
                            title = "Gimnasio",
                            description = "Llevar toalla",
                            startDate = LocalDate.ofEpochDay(20805),
                            time = LocalTime.of(19, 0),
                            repeatType = RepeatType.CUSTOM_DAYS,
                            weekDays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                            enabled = true,
                            nextOccurrence = LocalDateTime.parse("2026-12-18T19:00"),
                            snoozedUntil = 1797620763692,
                            lastTriggeredAt = 1797467760052,
                            createdAt = 1797467729218,
                        ),
                        Reminder(
                            id = 9,
                            title = "Dentista",
                            startDate = LocalDate.ofEpochDay(20804),
                            time = LocalTime.of(1, 36),
                            repeatType = RepeatType.ONCE,
                            enabled = false,
                            createdAt = 1,
                        ),
                    ),
                    db.reminderDao().getAll().sortedBy { it.id },
                )
                assertTrue(db.taskDao().observeAll().first().isEmpty())
                assertTrue(TaskRepository(db.taskDao()).add("Nueva"))
                assertEquals(listOf("Nueva"), db.taskDao().observeAll().first().map { it.title })
            }
        } finally {
            db.close()
        }
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
