package com.cloudspace.common

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PageTest {
    @Test
    fun `extra row indicates next page and is not returned`() {
        val page = Page.from(listOf(4L, 7L, 9L), 2) { it }
        assertEquals(listOf(4L, 7L), page.items)
        assertEquals(2, page.size)
        assertTrue(page.hasNext)
        assertEquals(7L, page.nextAfterId)
    }

    @Test
    fun `exactly full final page has no next cursor`() {
        val page = Page.from(listOf(4L, 7L), 2) { it }
        assertEquals(listOf(4L, 7L), page.items)
        assertFalse(page.hasNext)
        assertNull(page.nextAfterId)
    }

    @Test
    fun `invalid page sizes are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { Page.from(emptyList<Long>(), 0) { it } }
        assertThrows(IllegalArgumentException::class.java) { Page.from(emptyList<Long>(), 101) { it } }
    }

    @Test
    fun `empty page is final`() {
        val page = Page.from(emptyList<Long>(), 20) { it }
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasNext)
        assertNull(page.nextAfterId)
    }
}
