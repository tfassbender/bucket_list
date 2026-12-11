package com.tfassbender.bucketlist.image.model

/** The two stored variants of an image; the client creates both before uploading (doc/design.md, "Images"). */
enum class ImageSize(val fileSuffix: String, val maxBytes: Int) {
    FULL(".jpg", 5 * 1024 * 1024),
    THUMB(".thumb.jpg", 512 * 1024),
    ;

    /** The name used in image URLs (`size=full|thumb`). */
    val urlName: String get() = name.lowercase()

    companion object {
        fun fromUrlName(name: String?): ImageSize? = entries.firstOrNull { it.urlName == name }
    }
}

class ImageException(val error: ImageError, message: String) : RuntimeException(message)

enum class ImageError { INVALID_IMAGE, IMAGE_TOO_LARGE }

/**
 * The server doesn't process images, it only accepts what the client produced: JPEG files within the size
 * limit. Checking the magic bytes keeps other files (HTML, SVG with scripts, …) out of the image URLs.
 */
object ImageRules {

    private val JPEG_MAGIC = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

    fun validate(bytes: ByteArray, size: ImageSize) {
        if (bytes.size < JPEG_MAGIC.size || !bytes.copyOf(JPEG_MAGIC.size).contentEquals(JPEG_MAGIC)) {
            throw ImageException(ImageError.INVALID_IMAGE, "The ${size.urlName} image is not a JPEG file")
        }
        if (bytes.size > size.maxBytes) {
            throw ImageException(ImageError.IMAGE_TOO_LARGE, "The ${size.urlName} image has ${bytes.size} bytes")
        }
    }
}
