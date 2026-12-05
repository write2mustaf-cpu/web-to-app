package com.webtoapp.core.appmodifier

import com.webtoapp.ui.screens.moveLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CloneLinkOrderTest {

    private fun item(vararg ids: String) = CloneAdItem(
        links = ids.mapIndexed { index, id ->
            CloneAdLink(id = id, title = id, url = "https://example.com/$id", order = index)
        }
    )

    private fun idsOf(item: CloneAdItem) = item.links.sortedBy { it.order }.map { it.id }

    private fun ordersOf(item: CloneAdItem) = item.links.sortedBy { it.order }.map { it.order }

    @Test
    fun `moving down swaps with the next link and renumbers`() {
        val moved = item("a", "b", "c").moveLink(item("a", "b", "c").links[0], 1)

        assertEquals(listOf("b", "a", "c"), idsOf(moved))
        assertEquals(listOf(0, 1, 2), ordersOf(moved))
    }

    @Test
    fun `moving up swaps with the previous link and renumbers`() {
        val source = item("a", "b", "c")

        val moved = source.moveLink(source.links[2], -1)

        assertEquals(listOf("a", "c", "b"), idsOf(moved))
        assertEquals(listOf(0, 1, 2), ordersOf(moved))
    }

    @Test
    fun `moving the first link up changes nothing`() {
        val source = item("a", "b")

        assertSame(source, source.moveLink(source.links[0], -1))
    }

    @Test
    fun `moving the last link down changes nothing`() {
        val source = item("a", "b")

        assertSame(source, source.moveLink(source.links[1], 1))
    }

    @Test
    fun `an unknown link changes nothing`() {
        val source = item("a", "b")
        val foreign = CloneAdLink(id = "zzz", url = "https://example.com/zzz")

        assertSame(source, source.moveLink(foreign, 1))
    }

    @Test
    fun `reordering keeps every other field`() {
        val source = item("a", "b")

        val moved = source.moveLink(source.links[0], 1)

        assertEquals("https://example.com/a", moved.links.single { it.id == "a" }.url)
        assertEquals("a", moved.links.single { it.id == "a" }.title)
        assertEquals(source.links.size, moved.links.size)
    }

    @Test
    fun `reordering ignores the stored order and uses the sorted order`() {
        val source = CloneAdItem(
            links = listOf(
                CloneAdLink(id = "a", url = "https://example.com/a", order = 2),
                CloneAdLink(id = "b", url = "https://example.com/b", order = 0),
                CloneAdLink(id = "c", url = "https://example.com/c", order = 1)
            )
        )

        val moved = source.moveLink(source.links.single { it.id == "b" }, 1)

        assertEquals(listOf("c", "b", "a"), idsOf(moved))
        assertEquals(listOf(0, 1, 2), ordersOf(moved))
    }
}
