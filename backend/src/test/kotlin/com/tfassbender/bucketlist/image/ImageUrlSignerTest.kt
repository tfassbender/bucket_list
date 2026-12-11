package com.tfassbender.bucketlist.image

import com.tfassbender.bucketlist.image.model.ImageSize
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageUrlSignerTest {

    private val now: Instant = Instant.parse("2026-12-11T10:20:00Z")
    private val key = "test-key".toByteArray()
    private val signer = signerAt(now)

    private fun signerAt(instant: Instant) = ImageUrlSigner(key, Clock.fixed(instant, ZoneOffset.UTC))

    private fun parse(url: String): Map<String, String> =
        url.substringAfter('?').split('&').associate { it.substringBefore('=') to it.substringAfter('=') }

    @Test
    fun `a signed url is valid for its image and size until it expires`() {
        val query = parse(signer.url("img-1", ImageSize.THUMB))
        val exp = query.getValue("exp").toLong()
        val sig = query.getValue("sig")

        assertTrue(signer.isValid("img-1", ImageSize.THUMB, exp, sig))
        assertFalse(signer.isValid("img-2", ImageSize.THUMB, exp, sig))
        assertFalse(signer.isValid("img-1", ImageSize.FULL, exp, sig))
        assertFalse(signer.isValid("img-1", ImageSize.THUMB, exp + 3600, sig))
        assertFalse(signerAt(Instant.ofEpochSecond(exp)).isValid("img-1", ImageSize.THUMB, exp, sig))
        assertFalse(ImageUrlSigner("other-key".toByteArray(), Clock.systemUTC()).isValid("img-1", ImageSize.THUMB, exp, sig))
    }

    @Test
    fun `the expiry is rounded up to the hour, so urls are stable for cache hits`() {
        val first = signer.url("img-1", ImageSize.FULL)
        val laterInTheSameHour = signerAt(now.plus(Duration.ofMinutes(30))).url("img-1", ImageSize.FULL)

        assertEquals(first, laterInTheSameHour)
        assertEquals(Instant.parse("2026-12-12T11:00:00Z").epochSecond, parse(first).getValue("exp").toLong())
    }
}
