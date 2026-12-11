package com.tfassbender.bucketlist.space.model

import com.tfassbender.bucketlist.auth.model.UserId
import java.time.Instant

/**
 * A named list inside a space; [items] are in display order.
 *
 * [version] only covers the list's own fields (title, description, icon, color). Item changes have their
 * own versions, so editing the list never conflicts with someone adding or checking off items.
 */
data class BucketList(
    val id: ListId,
    val title: String,
    val description: String? = null,
    val icon: String,
    val color: String,
    val version: Long = 1,
    val createdBy: UserId,
    val createdAt: Instant,
    val updatedBy: UserId,
    val updatedAt: Instant,
    val items: List<Item> = emptyList(),
) {
    val doneCount: Int get() = items.count { it.done }

    fun imageIds(): List<ImageId> = items.flatMap { it.imageIds() }

    fun edit(baseVersion: Long, fields: ListFields, by: UserId, now: Instant): BucketList {
        if (baseVersion != version) {
            throw VersionConflictException(this, "List ${id.value} is at version $version, not $baseVersion")
        }
        val valid = fields.normalized()
        return copy(
            title = valid.title, description = valid.description, icon = valid.icon, color = valid.color,
            version = version + 1, updatedBy = by, updatedAt = now,
        )
    }

    fun item(itemId: ItemId): Item =
        items.firstOrNull { it.id == itemId }
            ?: throw SpaceException(SpaceError.ITEM_NOT_FOUND, "No item ${itemId.value} in list ${id.value}")

    fun addItem(item: Item): BucketList = copy(items = items + item)

    fun replaceItem(item: Item): BucketList {
        item(item.id)
        return copy(items = items.map { if (it.id == item.id) item else it })
    }

    fun removeItem(itemId: ItemId): BucketList {
        item(itemId)
        return copy(items = items.filterNot { it.id == itemId })
    }

    /**
     * Moves [itemId] directly after [afterItemId], or to the top if it is `null`. Sent as intent rather
     * than a whole order, so a concurrent add or move by someone else isn't lost.
     */
    fun moveItem(itemId: ItemId, afterItemId: ItemId?): BucketList {
        val moved = item(itemId)
        if (afterItemId == itemId) return this
        val rest = items.filterNot { it.id == itemId }
        val insertAt = if (afterItemId == null) 0 else rest.indexOfFirst { it.id == afterItemId } + 1
        if (insertAt == 0 && afterItemId != null) {
            throw SpaceException(SpaceError.ITEM_NOT_FOUND, "No item ${afterItemId.value} in list ${id.value}")
        }
        return copy(items = rest.subList(0, insertAt) + moved + rest.subList(insertAt, rest.size))
    }

    companion object {
        fun create(id: ListId, fields: ListFields, by: UserId, now: Instant): BucketList {
            val valid = fields.normalized()
            return BucketList(
                id = id, title = valid.title, description = valid.description, icon = valid.icon, color = valid.color,
                createdBy = by, createdAt = now, updatedBy = by, updatedAt = now,
            )
        }
    }
}
