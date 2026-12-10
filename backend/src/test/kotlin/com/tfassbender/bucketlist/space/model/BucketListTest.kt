package com.tfassbender.bucketlist.space.model

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertSame

class BucketListTest {

    @Test
    fun `move an item after another one`() {
        val list = listWithItems("a", "b", "c", "d")

        assertEquals(listOf("b", "c", "a", "d"), list.moveItem(ItemId("a"), ItemId("c")).titles())
        assertEquals(listOf("a", "b", "d", "c"), list.moveItem(ItemId("c"), ItemId("d")).titles())
    }

    @Test
    fun `move to the top with no predecessor`() {
        assertEquals(listOf("c", "a", "b"), listWithItems("a", "b", "c").moveItem(ItemId("c"), null).titles())
    }

    @Test
    fun `move after itself changes nothing`() {
        val list = listWithItems("a", "b")

        assertSame(list, list.moveItem(ItemId("a"), ItemId("a")))
    }

    @Test
    fun `move with an unknown item or predecessor fails`() {
        val list = listWithItems("a", "b")

        assertEquals(SpaceError.ITEM_NOT_FOUND, assertThrows<SpaceException> { list.moveItem(ItemId("x"), null) }.error)
        assertEquals(SpaceError.ITEM_NOT_FOUND, assertThrows<SpaceException> { list.moveItem(ItemId("a"), ItemId("x")) }.error)
    }

    @Test
    fun `edit with the current version increments it`() {
        val list = listWithItems()

        val edited = list.edit(1, ListFields(" Essen ", " ", "utensils", "coral"), EVA, NOW.plusSeconds(5))

        assertEquals("Essen", edited.title)
        assertEquals(null, edited.description)
        assertEquals(2, edited.version)
        assertEquals(EVA, edited.updatedBy)
    }

    @Test
    fun `edit with an outdated version is a conflict carrying the current list`() {
        val list = listWithItems().edit(1, ListFields("Neu", null, "plane", "sky"), EVA, NOW)

        val conflict = assertThrows<VersionConflictException> { list.edit(1, ListFields("Alt", null, "plane", "sky"), TOBIAS, NOW) }

        assertSame(list, conflict.current)
    }

    @Test
    fun `adding items does not change the list version`() {
        assertEquals(1, listWithItems("a", "b").version)
    }

    @Test
    fun `unknown icon and color are rejected`() {
        val badIcon = assertThrows<SpaceException> { ListFields("x", null, "rocket", "sky").normalized() }
        val badColor = assertThrows<SpaceException> { ListFields("x", null, "plane", "red").normalized() }

        assertEquals(SpaceError.INVALID_ICON, badIcon.error)
        assertEquals(SpaceError.INVALID_COLOR, badColor.error)
    }
}
