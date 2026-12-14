package com.tfassbender.bucketlist.sync

import com.tfassbender.bucketlist.data.remote.BucketList
import com.tfassbender.bucketlist.data.remote.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors frontend/src/sync/merge.test.ts and changes.test.ts. */
class SyncTest {

    private data class Fields(val title: String, val notes: String, val tags: List<String>)

    @Suppress("UNCHECKED_CAST")
    private val codec = FieldCodec<Fields>(
        values = { listOf(it.title, it.notes, it.tags) },
        fromValues = { Fields(it[0] as String, it[1] as String, it[2] as List<String>) },
    )
    private val base = Fields("Lisbon", "", listOf("Europe"))

    @Test
    fun `merges changes to different fields automatically`() {
        val result = mergeChanges(codec, base, base.copy(notes = "In spring"), base.copy(title = "Lisbon & Porto"))
        assertEquals(Fields("Lisbon & Porto", "In spring", listOf("Europe")), result.merged)
        assertEquals(emptyList<Int>(), result.conflicts)
    }

    @Test
    fun `reports a field changed by both sides to different values`() {
        assertEquals(listOf(0), mergeChanges(codec, base, base.copy(title = "Lisboa"), base.copy(title = "Lisbon & Porto")).conflicts)
    }

    @Test
    fun `is no conflict when both sides made the same change`() {
        val same = base.copy(tags = listOf("Europe", "Weekend"))
        assertEquals(emptyList<Int>(), mergeChanges(codec, base, same, same).conflicts)
    }

    @Test
    fun `keeps their value for fields the user did not touch`() {
        assertEquals(emptyList<String>(), mergeChanges(codec, base, base, base.copy(tags = emptyList())).merged.tags)
    }

    @Test
    fun `rebase keeps what was typed during a save and takes stored values for the rest`() {
        val sent = base.copy(notes = "In spring")
        val current = sent.copy(title = "Lisbon!") // typed while the request was running
        val stored = sent.copy(tags = listOf("Europe", "City")) // merged with someone else's change
        assertEquals(Fields("Lisbon!", "In spring", listOf("Europe", "City")), rebase(codec, current, sent, stored))
    }

    private fun item(id: String, version: Long = 1, updatedBy: String = ME, createdBy: String = ME) =
        Item(id = id, title = id, version = version, createdBy = createdBy, createdAt = "", updatedBy = updatedBy, updatedAt = "")

    private fun list(items: List<Item>, version: Long = 1, updatedBy: String = ME) =
        BucketList(id = "l", title = "l", icon = "star", color = "sky", version = version, createdBy = ME, createdAt = "", updatedBy = updatedBy, updatedAt = "", items = items)

    @Test
    fun `reports nothing for my own changes`() {
        val before = list(listOf(item("a"), item("b")))
        val after = list(listOf(item("a", 2), item("b"), item("c")), version = 2)
        assertEquals(Changes.NONE, listChanges(before, after, ME))
    }

    @Test
    fun `reports new and edited items of others with their authors`() {
        val before = list(listOf(item("a"), item("b")))
        val after = list(listOf(item("a", 2, EVA), item("b"), item("c", 1, EVA, EVA)))
        assertEquals(Changes(listOf("a", "c"), listOf(EVA), false), listChanges(before, after, ME))
    }

    @Test
    fun `reports list field changes, deletions and moves`() {
        assertEquals(listOf(EVA), listChanges(list(listOf(item("a"))), list(listOf(item("a")), 2, EVA), ME).authors)
        assertTrue(listChanges(list(listOf(item("a"), item("b"))), list(listOf(item("a"))), ME).unknownAuthor)
        assertTrue(listChanges(list(listOf(item("a"), item("b"))), list(listOf(item("b"), item("a"))), ME).unknownAuthor)
    }

    @Test
    fun `adding changes keeps each id and author once`() {
        val a = Changes(listOf("x"), listOf(EVA), false)
        val b = Changes(listOf("x", "y"), listOf(EVA), true)
        assertEquals(Changes(listOf("x", "y"), listOf(EVA), true), a + b)
    }

    private companion object {
        const val ME = "tobias"
        const val EVA = "eva"
    }
}
