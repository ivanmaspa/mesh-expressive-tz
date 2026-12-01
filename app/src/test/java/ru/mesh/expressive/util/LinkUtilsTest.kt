package ru.mesh.expressive.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkUtilsTest {

    @Test
    fun extractsUrlFromRealHomeworkPromptWithParens() {
        val text = "Выполнить задания ВПР, вариант 3 (задания 1, 2, 5, 6, 8-13; https://gordeevaln.ru/training/29492 )"
        val links = LinkUtils.extractLinks(text)
        assertEquals(1, links.size)
        assertEquals("https://gordeevaln.ru/training/29492", links[0].displayUrl)
        assertEquals("https://gordeevaln.ru/training/29492", links[0].targetUrl)
    }

    @Test
    fun trimsTrailingPunctuationWithoutBreakingBalancedParens() {
        val text = "См. (https://ru.wikipedia.org/wiki/Кот_(значения)), а также https://example.org/test."
        val links = LinkUtils.extractLinks(text)
        assertEquals(2, links.size)
        assertEquals("https://ru.wikipedia.org/wiki/Кот_(значения)", links[0].targetUrl)
        assertEquals("https://example.org/test", links[1].targetUrl)
    }

    @Test
    fun normalizesWwwAndBareDomainLinks() {
        val text = "Посмотреть www.yaklass.ru/p/algebra и resh.edu.ru/lesson/12!"
        val links = LinkUtils.extractLinks(text)
        assertEquals(2, links.size)
        assertEquals("www.yaklass.ru/p/algebra", links[0].displayUrl)
        assertEquals("https://www.yaklass.ru/p/algebra", links[0].targetUrl)
        assertEquals("resh.edu.ru/lesson/12", links[1].displayUrl)
        assertEquals("https://resh.edu.ru/lesson/12", links[1].targetUrl)
    }

    @Test
    fun ignoresEmailsAndOrdinaryNumbers() {
        val text = "Параграф 14, № 14.1 - 14.8, с.12, т.д., почта teacher@school.ru"
        val links = LinkUtils.extractLinks(text)
        assertTrue(links.isEmpty())
    }
}
