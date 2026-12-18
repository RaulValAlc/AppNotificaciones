package es.personal.recordatorios.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskTitleTest {

    @Test
    fun trimsAndCollapsesWhitespace() {
        assertEquals("Comprar pan y leche", TaskRepository.normalizeTitle("  Comprar  pan\n y\tleche "))
    }

    @Test
    fun blankBecomesEmpty() {
        assertEquals("", TaskRepository.normalizeTitle(" \n\t "))
    }

    @Test
    fun limitsLength() {
        assertEquals(Task.MAX_TITLE_LENGTH, TaskRepository.normalizeTitle("a".repeat(500)).length)
    }
}
