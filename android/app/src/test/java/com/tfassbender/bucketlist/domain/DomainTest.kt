package com.tfassbender.bucketlist.domain

import com.tfassbender.bucketlist.data.ImagePreparer
import com.tfassbender.bucketlist.ui.common.joinNames
import com.tfassbender.bucketlist.ui.common.richText
import com.tfassbender.bucketlist.ui.invite.inviteTokenFrom
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset
import java.util.Locale

/** Ports of the web's lib/ helpers (order.test.ts, TagEditor.test.tsx, resizeImage.test.ts, …). */
class DomainTest {

    private fun ids(entries: List<String>) = entries.joinToString("")

    @Test
    fun `moveAfter mirrors the server's move`() {
        val items = listOf("a", "b", "c", "d")
        assertEquals("cabd", ids(moveAfter(items, "c", null) { it }))
        assertEquals("bcad", ids(moveAfter(items, "a", "c") { it }))
        assertEquals("adbc", ids(moveAfter(items, "d", "a") { it }))
        assertEquals("abcd", ids(moveAfter(items, "x", "a") { it }))
    }

    @Test
    fun `a drag result becomes move-after`() {
        assertNull(afterIdInOrder(listOf("c", "a", "b"), "c"))
        assertEquals("b", afterIdInOrder(listOf("a", "b", "c"), "c"))
    }

    @Test
    fun `tags are trimmed, unique ignoring case and limited`() {
        assertEquals(listOf("Europe"), Tags.add(emptyList(), "  #Europe "))
        assertEquals(listOf("Europe"), Tags.add(listOf("Europe"), "europe"))
        assertEquals(emptyList<String>(), Tags.add(emptyList(), "   "))
        assertEquals(30, Tags.add(emptyList(), "x".repeat(40)).single().length)
        val ten = (1..10).map { "t$it" }
        assertEquals(ten, Tags.add(ten, "eleven"))
    }

    @Test
    fun `tag counts are sorted with their numbers`() {
        val counts = Tags.counts(listOf(listOf("b", "a"), listOf("a"), emptyList()), Locale.GERMAN)
        assertEquals(listOf("a" to 2, "b" to 1), counts)
    }

    @Test
    fun `person and tag colors match the web app's hash`() {
        // Expected values computed with personColor from frontend/src/lib/listStyle.ts.
        assertEquals("violet", ListStyle.personColor("40d3dd6a-311b-4621-8696-2eac9e38dd73"))
        assertEquals("violet", ListStyle.tagColor("Winter"))
        assertEquals("amber", ListStyle.tagColor("Europa"))
        assertEquals("sky", ListStyle.tagColor("asien"))
        assertEquals("coral", ListStyle.tagColor("Frühling"))
        assertEquals("sky", ListStyle.tagColor("🎉 party"))
        assertEquals("lime", ListStyle.personColor("a"))
    }

    @Test
    fun `unknown icons and colors fall back`() {
        assertEquals("star", ListStyle.knownIcon("rocket"))
        assertEquals("sky", ListStyle.knownColor("black"))
    }

    @Test
    fun `format helpers`() {
        assertEquals("example.com/path", Format.displayUrl("https://example.com/path/"))
        assertEquals(true, Format.isHttpUrl("HTTP://x"))
        assertEquals(false, Format.isHttpUrl("ftp://x"))
        assertNull(Format.emptyToNull("  "))
        assertEquals("a", Format.emptyToNull(" a "))
        assertEquals(0, Format.percent(0, 0))
        assertEquals(33, Format.percent(1, 3))
        assertEquals("15. Februar 2027", Format.localDate("2027-02-15", Locale.GERMAN))
        assertEquals("February 15, 2027", Format.localDate("2027-02-15", Locale.ENGLISH))
        assertEquals("14. Dezember 2026", Format.date("2026-12-14T09:54:12.0564Z", Locale.GERMAN, ZoneOffset.UTC))
    }

    @Test
    fun `languages fall back to the supported ones`() {
        assertEquals("en", Languages.toSupported("en-US"))
        assertNull(Languages.toSupported("fr"))
        assertNull(Languages.toSupported(null))
    }

    @Test
    fun `images are scaled down to the long edge and never up`() {
        assertEquals(2000 to 1333, ImagePreparer.fitWithin(3000, 2000, 2000))
        assertEquals(320 to 480, ImagePreparer.fitWithin(2000, 3000, 480))
        assertEquals(100 to 50, ImagePreparer.fitWithin(100, 50, 480))
    }

    @Test
    fun `invite tokens come from links or bare tokens`() {
        assertEquals("abc_DEF-1", inviteTokenFrom(" https://bucket.example/invite/abc_DEF-1 "))
        assertEquals("abc", inviteTokenFrom("http://localhost:5175/invite/abc?x=1"))
        assertEquals("abc", inviteTokenFrom("abc"))
        assertNull(inviteTokenFrom("https://bucket.example/spaces/1"))
        assertNull(inviteTokenFrom(""))
    }

    @Test
    fun `names are joined like Intl ListFormat`() {
        assertEquals("Eva", joinNames(listOf("Eva"), "und"))
        assertEquals("Eva und Tom", joinNames(listOf("Eva", "Tom"), "und"))
        assertEquals("Eva, Tom und Lea", joinNames(listOf("Eva", "Tom", "Lea"), "und"))
    }

    @Test
    fun `rich text renders the bold part`() {
        val text = richText("<b>3</b> von 5 erledigt", Color.Red)
        assertEquals("3 von 5 erledigt", text.text)
        assertEquals(1, text.spanStyles.size)
        assertEquals(0 until 1, text.spanStyles.single().let { it.start until it.end })
    }

    @Test
    fun `initials`() {
        assertEquals("E", initial(" eva"))
        assertEquals("?", initial(""))
    }
}
