package com.tfassbender.bucketlist.space

import com.tfassbender.bucketlist.auth.AuthTokens
import com.tfassbender.bucketlist.auth.model.UserId
import com.tfassbender.bucketlist.image.ImageStore
import com.tfassbender.bucketlist.space.model.BucketList
import com.tfassbender.bucketlist.space.model.ImageId
import com.tfassbender.bucketlist.space.model.Invite
import com.tfassbender.bucketlist.space.model.Item
import com.tfassbender.bucketlist.space.model.ItemFields
import com.tfassbender.bucketlist.space.model.ItemId
import com.tfassbender.bucketlist.space.model.ItemImage
import com.tfassbender.bucketlist.space.model.ListFields
import com.tfassbender.bucketlist.space.model.ListId
import com.tfassbender.bucketlist.space.model.Space
import com.tfassbender.bucketlist.space.model.SpaceError
import com.tfassbender.bucketlist.space.model.SpaceException
import com.tfassbender.bucketlist.space.model.SpaceId
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** A freshly created invite; [rawToken] goes into the link and is never stored. */
data class CreatedInvite(val rawToken: String, val expiresAt: Instant)

data class InvitePreview(val space: Space, val invite: Invite, val alreadyMember: Boolean)

/**
 * The use cases around spaces, lists and items. Every operation checks that the caller is a member of
 * the space (non-members get [SpaceError.SPACE_NOT_FOUND]) and runs under a per-space lock, so two
 * concurrent writes to the same space file can't overwrite each other.
 *
 * Image files are deleted after the space is saved, so a failure leaves at most an unreferenced file,
 * never an item pointing to a missing image.
 */
@ApplicationScoped
class SpaceService(
    private val spaces: SpaceRepository,
    private val images: ImageStore,
    private val clock: Clock,
    private val inviteTtl: Duration,
    private val idGenerator: () -> String,
) {

    @Inject
    constructor(
        spaces: SpaceRepository,
        images: ImageStore,
        clock: Clock,
        @ConfigProperty(name = "bucketlist.invites.ttl-days", defaultValue = "7")
        inviteTtlDays: Long,
    ) : this(spaces, images, clock, Duration.ofDays(inviteTtlDays), idGenerator = { UUID.randomUUID().toString() })

    private val locks = ConcurrentHashMap<SpaceId, Any>()
    private val personalSpaceLock = Any()

    // ---- Spaces -------------------------------------------------------------------------------------

    /** The user's spaces: the personal one first (created on first use), then the shared ones by name. */
    fun listSpaces(userId: UserId): List<Space> {
        val personal = personalSpaceOf(userId)
        val shared = spaces.findAll().filter { !it.personal && it.isMember(userId) }.sortedBy { it.name.lowercase() }
        return listOf(personal) + shared
    }

    fun createSpace(userId: UserId, name: String): Space {
        val space = Space.shared(SpaceId(idGenerator()), name, userId, clock.instant())
        spaces.save(space)
        return space
    }

    fun getSpace(userId: UserId, spaceId: SpaceId): Space = requireMember(userId, spaceId)

    fun renameSpace(userId: UserId, spaceId: SpaceId, name: String): Space =
        modify(userId, spaceId) { it.rename(name) }

    fun leaveSpace(userId: UserId, spaceId: SpaceId, newOwnerId: UserId?) {
        withLock(spaceId) {
            val space = requireMember(userId, spaceId)
            val remaining = space.leave(userId, newOwnerId)
            if (remaining != null) {
                spaces.save(remaining)
            } else {
                spaces.delete(spaceId)
                deleteImageFiles(space.imageIds())
            }
        }
    }

    // ---- Invites ------------------------------------------------------------------------------------

    fun createInvite(userId: UserId, spaceId: SpaceId): CreatedInvite {
        val rawToken = AuthTokens.newRawToken()
        val now = clock.instant()
        val invite = Invite(AuthTokens.hash(rawToken), userId, now, now.plus(inviteTtl))
        modify(userId, spaceId) { it.addInvite(invite, now) }
        return CreatedInvite(rawToken, invite.expiresAt)
    }

    fun previewInvite(userId: UserId, rawToken: String): InvitePreview {
        val tokenHash = AuthTokens.hash(rawToken)
        val now = clock.instant()
        val space = findSpaceWithInvite(tokenHash, now)
        return InvitePreview(space, space.findInvite(tokenHash, now)!!, space.isMember(userId))
    }

    fun acceptInvite(userId: UserId, rawToken: String): Space {
        val tokenHash = AuthTokens.hash(rawToken)
        val spaceId = findSpaceWithInvite(tokenHash, clock.instant()).id
        return withLock(spaceId) {
            // Re-read under the lock: the invite may have been used in the meantime.
            val space = spaces.findById(spaceId) ?: throw inviteNotFound()
            space.acceptInvite(tokenHash, userId, clock.instant()).also(spaces::save)
        }
    }

    // ---- Lists --------------------------------------------------------------------------------------

    fun createList(userId: UserId, spaceId: SpaceId, fields: ListFields): Pair<Space, BucketList> {
        val list = BucketList.create(ListId(idGenerator()), fields, userId, clock.instant())
        return modify(userId, spaceId) { it.addList(list) } to list
    }

    fun getList(userId: UserId, spaceId: SpaceId, listId: ListId): Pair<Space, BucketList> {
        val space = requireMember(userId, spaceId)
        return space to space.list(listId)
    }

    fun updateList(userId: UserId, spaceId: SpaceId, listId: ListId, baseVersion: Long, fields: ListFields): Pair<Space, BucketList> =
        modifyList(userId, spaceId, listId) { it.edit(baseVersion, fields, userId, clock.instant()) }

    fun deleteList(userId: UserId, spaceId: SpaceId, listId: ListId) {
        lateinit var removedImages: List<ImageId>
        modify(userId, spaceId) { space ->
            removedImages = space.list(listId).imageIds()
            space.removeList(listId)
        }
        deleteImageFiles(removedImages)
    }

    /** Moves a list into another space; the caller must be a member of both. */
    fun moveList(userId: UserId, spaceId: SpaceId, listId: ListId, targetSpaceId: SpaceId): Pair<Space, BucketList> {
        if (targetSpaceId == spaceId) return getList(userId, spaceId, listId)
        // Lock both spaces in a fixed order, so two opposite moves can't deadlock.
        val (first, second) = listOf(spaceId, targetSpaceId).sortedBy { it.value }
        return withLock(first) {
            withLock(second) {
                val source = requireMember(userId, spaceId)
                val target = requireMember(userId, targetSpaceId)
                val list = source.list(listId)
                val updatedTarget = target.addList(list)
                spaces.save(updatedTarget)
                spaces.save(source.removeList(listId))
                updatedTarget to list
            }
        }
    }

    /** Changes the position of a list within its space; [afterListId] `null` moves it to the top. */
    fun reorderList(userId: UserId, spaceId: SpaceId, listId: ListId, afterListId: ListId?) {
        modify(userId, spaceId) { it.moveList(listId, afterListId) }
    }

    // ---- Items --------------------------------------------------------------------------------------

    fun addItem(userId: UserId, spaceId: SpaceId, listId: ListId, fields: ItemFields): Item {
        val item = Item.create(ItemId(idGenerator()), fields, userId, clock.instant())
        modifyList(userId, spaceId, listId) { it.addItem(item) }
        return item
    }

    fun getItem(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId): Triple<Space, BucketList, Item> {
        val (space, list) = getList(userId, spaceId, listId)
        return Triple(space, list, list.item(itemId))
    }

    fun updateItem(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, baseVersion: Long, fields: ItemFields): Item =
        modifyItem(userId, spaceId, listId, itemId) { it.edit(baseVersion, fields, userId, clock.instant()) }

    fun setItemDone(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, done: Boolean): Item =
        modifyItem(userId, spaceId, listId, itemId) { it.markDone(done, userId, clock.instant()) }

    fun moveItem(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, afterItemId: ItemId?) {
        modifyList(userId, spaceId, listId) { it.moveItem(itemId, afterItemId) }
    }

    fun deleteItem(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId) {
        lateinit var removedImages: List<ImageId>
        modifyList(userId, spaceId, listId) { list ->
            removedImages = list.item(itemId).imageIds()
            list.removeItem(itemId)
        }
        deleteImageFiles(removedImages)
    }

    // ---- Images -------------------------------------------------------------------------------------

    /**
     * Stores the files first (which validates them) and then adds the image to the item. If the item can't
     * take it (not a member, item gone, too many images), the files are removed again.
     */
    fun addImage(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, image: ByteArray, thumbnail: ByteArray): Item {
        requireMember(userId, spaceId)
        val imageId = ImageId(idGenerator())
        images.write(imageId.value, image, thumbnail)
        try {
            val now = clock.instant()
            return modifyItem(userId, spaceId, listId, itemId) { it.addImage(ItemImage(imageId, userId, now), now) }
        } catch (e: RuntimeException) {
            deleteImageFiles(listOf(imageId))
            throw e
        }
    }

    fun removeImage(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, imageId: ImageId): Item {
        val item = modifyItem(userId, spaceId, listId, itemId) { it.removeImage(imageId, userId, clock.instant()) }
        deleteImageFiles(listOf(imageId))
        return item
    }

    // ---- Helpers ------------------------------------------------------------------------------------

    private fun personalSpaceOf(userId: UserId): Space = synchronized(personalSpaceLock) {
        spaces.findAll().firstOrNull { it.personal && it.isMember(userId) }
            ?: Space.personal(SpaceId(idGenerator()), userId, clock.instant()).also(spaces::save)
    }

    private fun findSpaceWithInvite(tokenHash: String, now: Instant): Space =
        spaces.findAll().firstOrNull { it.findInvite(tokenHash, now) != null } ?: throw inviteNotFound()

    private fun inviteNotFound() = SpaceException(SpaceError.INVITE_NOT_FOUND, "Invite not found or expired")

    private fun requireMember(userId: UserId, spaceId: SpaceId): Space {
        val space = spaces.findById(spaceId)
        if (space == null || !space.isMember(userId)) {
            throw SpaceException(SpaceError.SPACE_NOT_FOUND, "Space ${spaceId.value} not found for ${userId.value}")
        }
        return space
    }

    private fun modify(userId: UserId, spaceId: SpaceId, change: (Space) -> Space): Space =
        withLock(spaceId) { change(requireMember(userId, spaceId)).also(spaces::save) }

    private fun modifyList(userId: UserId, spaceId: SpaceId, listId: ListId, change: (BucketList) -> BucketList): Pair<Space, BucketList> {
        lateinit var changed: BucketList
        val space = modify(userId, spaceId) { space ->
            changed = change(space.list(listId))
            space.replaceList(changed)
        }
        return space to changed
    }

    private fun modifyItem(userId: UserId, spaceId: SpaceId, listId: ListId, itemId: ItemId, change: (Item) -> Item): Item {
        lateinit var changed: Item
        modifyList(userId, spaceId, listId) { list ->
            changed = change(list.item(itemId))
            list.replaceItem(changed)
        }
        return changed
    }

    private fun deleteImageFiles(imageIds: List<ImageId>) = images.delete(imageIds.map { it.value })

    private fun <T> withLock(spaceId: SpaceId, action: () -> T): T =
        synchronized(locks.computeIfAbsent(spaceId) { Any() }) { action() }
}
