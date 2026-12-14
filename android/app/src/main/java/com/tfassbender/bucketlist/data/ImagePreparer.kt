package com.tfassbender.bucketlist.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** A photo ready for upload: a JPEG of at most 2000 px plus a thumbnail of at most 480 px. */
class PreparedImage(val image: ByteArray, val thumbnail: ByteArray)

/**
 * Port of frontend/src/lib/resizeImage.ts (doc/design.md, "Images"): phone photos are 5 to 10 MB, so every
 * photo is scaled down and re-encoded before uploading. ImageDecoder applies the EXIF orientation; the new
 * JPEG carries no EXIF data at all, so the GPS position never reaches the server.
 */
class ImagePreparer(private val contentResolver: ContentResolver) {

    suspend fun prepare(uri: Uri): PreparedImage = withContext(Dispatchers.Default) {
        val image = encode(decode(uri, FULL_LONG_EDGE))
        val thumbnail = encode(decode(uri, THUMB_LONG_EDGE))
        PreparedImage(image, thumbnail)
    }

    private fun decode(uri: Uri, maxLongEdge: Int): Bitmap {
        val source = ImageDecoder.createSource(contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val (width, height) = fitWithin(info.size.width, info.size.height, maxLongEdge)
            decoder.setTargetSize(width, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun encode(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    companion object {
        const val FULL_LONG_EDGE = 2000
        const val THUMB_LONG_EDGE = 480
        const val JPEG_QUALITY = 85

        /** Scales (width, height) down so the long edge is at most [maxLongEdge]; never scales up. */
        fun fitWithin(width: Int, height: Int, maxLongEdge: Int): Pair<Int, Int> {
            val scale = minOf(1.0, maxLongEdge.toDouble() / max(width, height))
            return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
        }
    }
}
