package com.tfassbender.bucketlist.image

import com.tfassbender.bucketlist.image.model.ImageSize
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Signed, expiring image URLs. A plain `<img src>` can't send the bearer token, so the API hands these URLs
 * to space members only, and the signature replaces the membership check when the image is loaded.
 *
 * The expiry is rounded up to the next full hour, so a URL stays the same for an hour and the browser can
 * serve it from its cache instead of downloading the image again on every refetch.
 */
class ImageUrlSigner(
    private val key: ByteArray,
    private val clock: Clock,
    private val lifetime: Duration = Duration.ofHours(24),
) {

    fun url(imageId: String, size: ImageSize): String {
        val expiresAt = roundUpToHour(clock.instant().plus(lifetime).epochSecond)
        return "/api/images/$imageId?size=${size.urlName}&exp=$expiresAt&sig=${signature(imageId, size, expiresAt)}"
    }

    fun isValid(imageId: String, size: ImageSize, expiresAt: Long, signature: String): Boolean {
        if (expiresAt <= clock.instant().epochSecond) return false
        val expected = signature(imageId, size, expiresAt).toByteArray()
        // Constant-time comparison, so the signature can't be guessed byte by byte from response times.
        return MessageDigest.isEqual(expected, signature.toByteArray())
    }

    fun secondsUntil(expiresAt: Long): Long = (expiresAt - clock.instant().epochSecond).coerceAtLeast(0)

    private fun signature(imageId: String, size: ImageSize, expiresAt: Long): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(key, ALGORITHM))
        val digest = mac.doFinal("$imageId|${size.urlName}|$expiresAt".toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun roundUpToHour(epochSecond: Long): Long = (epochSecond + HOUR - 1) / HOUR * HOUR

    private companion object {
        const val ALGORITHM = "HmacSHA256"
        const val HOUR = 3600L
    }
}
