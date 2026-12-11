package com.tfassbender.bucketlist.image

import com.tfassbender.bucketlist.image.model.ImageRules
import com.tfassbender.bucketlist.image.model.ImageSize
import org.jboss.logging.Logger
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists

/**
 * Stores `<imagesDir>/<imageId>.jpg` plus `<imageId>.thumb.jpg`. The files are flat (not per space), so
 * moving a list to another space doesn't touch them; which item an image belongs to is stored in the space.
 */
class ImageStore(private val imagesDir: Path) {

    private val log = Logger.getLogger(ImageStore::class.java)

    /** Validates both variants and writes them; nothing is written if either is invalid. */
    fun write(imageId: String, image: ByteArray, thumbnail: ByteArray) {
        ImageRules.validate(image, ImageSize.FULL)
        ImageRules.validate(thumbnail, ImageSize.THUMB)
        Files.createDirectories(imagesDir)
        writeAtomically(file(imageId, ImageSize.FULL), image)
        writeAtomically(file(imageId, ImageSize.THUMB), thumbnail)
    }

    /** The stored file, or `null` if there is none. */
    fun find(imageId: String, size: ImageSize): Path? = file(imageId, size).takeIf { it.exists() }

    /**
     * Best effort: a file that can't be deleted is only logged. The space data is already saved at this
     * point, so a leftover file is merely unreferenced, never shown.
     */
    fun delete(imageIds: Collection<String>) {
        for (imageId in imageIds) {
            for (size in ImageSize.entries) {
                try {
                    Files.deleteIfExists(file(imageId, size))
                } catch (e: IOException) {
                    log.warnf(e, "Could not delete image file %s (%s)", imageId, size)
                }
            }
        }
    }

    private fun writeAtomically(target: Path, bytes: ByteArray) {
        val temp = Files.createTempFile(imagesDir, ".upload-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    // The id ends up in a file path (and comes from a URL when serving), so it must not escape the directory.
    private fun file(imageId: String, size: ImageSize): Path {
        require(imageId.isNotBlank() && imageId.all { it.isLetterOrDigit() || it == '-' }) { "Invalid image id: '$imageId'" }
        return imagesDir.resolve(imageId + size.fileSuffix)
    }
}
