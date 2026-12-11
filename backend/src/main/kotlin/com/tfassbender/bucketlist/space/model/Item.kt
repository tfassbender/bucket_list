package com.tfassbender.bucketlist.space.model

import com.tfassbender.bucketlist.auth.model.UserId
import java.time.Instant
import java.time.LocalDate

/** Metadata of a photo of an item; the files are kept by the image store under [id]. */
data class ItemImage(
    val id: ImageId,
    val createdBy: UserId,
    val createdAt: Instant,
)

/**
 * One bucket-list entry. [version] increases with every change and is used for optimistic locking
 * (see doc/sync.md).
 */
data class Item(
    val id: ItemId,
    val title: String,
    val notes: String? = null,
    val done: Boolean = false,
    val doneAt: Instant? = null,
    val doneBy: UserId? = null,
    val tags: List<String> = emptyList(),
    val targetDate: LocalDate? = null,
    val link: String? = null,
    val location: String? = null,
    val images: List<ItemImage> = emptyList(),
    val version: Long = 1,
    val createdBy: UserId,
    val createdAt: Instant,
    val updatedBy: UserId,
    val updatedAt: Instant,
) {
    fun edit(baseVersion: Long, fields: ItemFields, by: UserId, now: Instant): Item {
        if (baseVersion != version) {
            throw VersionConflictException(this, "Item ${id.value} is at version $version, not $baseVersion")
        }
        val valid = fields.normalized()
        return copy(
            title = valid.title, notes = valid.notes, tags = valid.tags, targetDate = valid.targetDate,
            link = valid.link, location = valid.location,
            version = version + 1, updatedBy = by, updatedAt = now,
        )
    }

    /** Checking off is sent as intent: it always applies, and repeating it changes nothing. */
    fun markDone(done: Boolean, by: UserId, now: Instant): Item {
        if (done == this.done) return this
        return copy(
            done = done,
            doneAt = if (done) now else null,
            doneBy = if (done) by else null,
            version = version + 1, updatedBy = by, updatedAt = now,
        )
    }

    /** Sent as intent (no base version), so it never conflicts with someone editing the text fields. */
    fun addImage(image: ItemImage, now: Instant): Item {
        requireValid(images.size < MAX_IMAGES, SpaceError.TOO_MANY_IMAGES, "number of images")
        return copy(images = images + image, version = version + 1, updatedBy = image.createdBy, updatedAt = now)
    }

    /** Removing an image that is already gone changes nothing, like every delete (doc/sync.md). */
    fun removeImage(imageId: ImageId, by: UserId, now: Instant): Item {
        if (images.none { it.id == imageId }) return this
        return copy(images = images.filterNot { it.id == imageId }, version = version + 1, updatedBy = by, updatedAt = now)
    }

    fun imageIds(): List<ImageId> = images.map { it.id }

    companion object {
        const val MAX_IMAGES = 20

        fun create(id: ItemId, fields: ItemFields, by: UserId, now: Instant): Item {
            val valid = fields.normalized()
            return Item(
                id = id, title = valid.title, notes = valid.notes, tags = valid.tags, targetDate = valid.targetDate,
                link = valid.link, location = valid.location,
                createdBy = by, createdAt = now, updatedBy = by, updatedAt = now,
            )
        }
    }
}
