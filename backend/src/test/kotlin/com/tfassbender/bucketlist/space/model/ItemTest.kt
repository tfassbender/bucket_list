package com.tfassbender.bucketlist.space.model

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class ItemTest {

    private val item = Item.create(ItemId("i"), ItemFields("Nordlichter sehen"), TOBIAS, NOW)

    @Test
    fun `fields are trimmed, blank optionals become null and tags are de-duplicated`() {
        val fields = ItemFields(
            title = "  Island ", notes = "  ", tags = listOf("Reise", " reise", "", "Natur"),
            targetDate = LocalDate.of(2027, 6, 30), link = " https://example.com/a ", location = " ",
        ).normalized()

        assertEquals("Island", fields.title)
        assertNull(fields.notes)
        assertEquals(listOf("Reise", "Natur"), fields.tags)
        assertEquals("https://example.com/a", fields.link)
        assertNull(fields.location)
    }

    @Test
    fun `only http and https links are accepted`() {
        val error = assertThrows<SpaceException> { ItemFields("x", link = "javascript:alert(1)").normalized() }

        assertEquals(SpaceError.INVALID_LINK, error.error)
    }

    @Test
    fun `too many or too long tags are rejected`() {
        val tooMany = assertThrows<SpaceException> { ItemFields("x", tags = (1..11).map { "t$it" }).normalized() }
        val tooLong = assertThrows<SpaceException> { ItemFields("x", tags = listOf("a".repeat(31))).normalized() }

        assertEquals(SpaceError.INVALID_TAGS, tooMany.error)
        assertEquals(SpaceError.INVALID_TAGS, tooLong.error)
    }

    @Test
    fun `blank title is rejected`() {
        assertEquals(SpaceError.INVALID_TITLE, assertThrows<SpaceException> { ItemFields("  ").normalized() }.error)
    }

    @Test
    fun `checking off records who and when, unchecking clears it`() {
        val done = item.markDone(true, EVA, NOW.plusSeconds(1))
        val undone = done.markDone(false, TOBIAS, NOW.plusSeconds(2))

        assertEquals(EVA, done.doneBy)
        assertEquals(NOW.plusSeconds(1), done.doneAt)
        assertEquals(2, done.version)
        assertNull(undone.doneBy)
        assertNull(undone.doneAt)
        assertEquals(3, undone.version)
    }

    @Test
    fun `checking off twice changes nothing`() {
        val done = item.markDone(true, EVA, NOW)

        assertSame(done, done.markDone(true, TOBIAS, NOW.plusSeconds(1)))
    }

    @Test
    fun `edit with an outdated version is a conflict`() {
        val edited = item.edit(1, ItemFields("Neu"), EVA, NOW)

        val conflict = assertThrows<VersionConflictException> { edited.edit(1, ItemFields("Alt"), TOBIAS, NOW) }

        assertSame(edited, conflict.current)
    }

    @Test
    fun `images are added up to the limit and removing a missing one changes nothing`() {
        val full = (1..Item.MAX_IMAGES).fold(item) { current, n -> current.addImage(ItemImage(ImageId("img$n"), EVA, NOW), NOW) }

        val error = assertThrows<SpaceException> { full.addImage(ItemImage(ImageId("one-more"), EVA, NOW), NOW) }
        val removed = full.removeImage(ImageId("img1"), TOBIAS, NOW)

        assertEquals(SpaceError.TOO_MANY_IMAGES, error.error)
        assertEquals(item.version + Item.MAX_IMAGES, full.version)
        assertEquals(Item.MAX_IMAGES - 1, removed.images.size)
        assertSame(removed, removed.removeImage(ImageId("img1"), TOBIAS, NOW))
    }
}
