package ru.mesh.expressive.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.mesh.expressive.ui.theme.ScoreGreenContainerDark
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreRedContainerDark
import ru.mesh.expressive.ui.theme.ScoreRedDark

class MarkBadgeFormattingTest {

    @Test
    fun `formatMarkBadgeText shortens credit and non-credit marks`() {
        assertEquals("Н/З", formatMarkBadgeText("Незачёт", null))
        assertEquals("Н/З", formatMarkBadgeText("Незачет", 0))
        assertEquals("Н/З", formatMarkBadgeText("Не зачтено", null))
        assertEquals("Н/З", formatMarkBadgeText("Н/З", null))
        assertEquals("З", formatMarkBadgeText("Зачёт", null))
        assertEquals("З", formatMarkBadgeText("Зачет", 0))
        assertEquals("З", formatMarkBadgeText("Зачтено", null))
        assertEquals("А", formatMarkBadgeText("Аттестован", null))
        assertEquals("Н/А", formatMarkBadgeText("Не аттестован", null))
        assertEquals("ОСВ", formatMarkBadgeText("Освобождён", null))
        assertEquals("См", formatMarkBadgeText("Смотрел", null))
    }

    @Test
    fun `getMarkPlaqueColors maps text marks to semantic colors`() {
        val (failBg, failFg, _) = getMarkPlaqueColors("Незачёт", 0, isPoint = false, isExpired = false, isDark = true)
        assertEquals(ScoreRedContainerDark, failBg)
        assertEquals(ScoreRedDark, failFg)

        val (passBg, passFg, _) = getMarkPlaqueColors("Зачёт", 0, isPoint = false, isExpired = false, isDark = true)
        assertEquals(ScoreGreenContainerDark, passBg)
        assertEquals(ScoreGreenDark, passFg)
    }
}
