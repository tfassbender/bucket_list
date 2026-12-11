package com.tfassbender.bucketlist.image

import com.tfassbender.bucketlist.image.model.ImageError
import com.tfassbender.bucketlist.image.model.ImageException
import com.tfassbender.bucketlist.image.model.ImageSize
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageStoreTest {

    @TempDir
    lateinit var dir: Path

    private val store by lazy { ImageStore(dir) }
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 42)

    @Test
    fun `stores both variants and deletes them`() {
        val thumb = jpeg + 7

        store.write("img-1", jpeg, thumb)

        assertContentEquals(jpeg, Files.readAllBytes(store.find("img-1", ImageSize.FULL)!!))
        assertContentEquals(thumb, Files.readAllBytes(store.find("img-1", ImageSize.THUMB)!!))
        store.delete(listOf("img-1", "unknown"))
        assertNull(store.find("img-1", ImageSize.FULL))
        assertNull(store.find("img-1", ImageSize.THUMB))
    }

    @Test
    fun `only JPEG files within the size limits are accepted`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())
        val bigThumbnail = jpeg + ByteArray(ImageSize.THUMB.maxBytes)

        val wrongType = assertThrows<ImageException> { store.write("img-1", png, jpeg) }
        val tooLarge = assertThrows<ImageException> { store.write("img-1", jpeg, bigThumbnail) }

        assertEquals(ImageError.INVALID_IMAGE, wrongType.error)
        assertEquals(ImageError.IMAGE_TOO_LARGE, tooLarge.error)
        assertNull(store.find("img-1", ImageSize.FULL))
    }

    @Test
    fun `ids that could escape the directory are rejected`() {
        assertThrows<IllegalArgumentException> { store.find("../users/x", ImageSize.FULL) }
        assertThrows<IllegalArgumentException> { store.find("a.b", ImageSize.FULL) }
    }
}
