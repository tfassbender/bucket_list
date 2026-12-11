package com.tfassbender.bucketlist.space.model

import com.tfassbender.bucketlist.auth.model.UserId
import java.time.Instant

enum class Role { OWNER, MEMBER }

data class Membership(
    val userId: UserId,
    val role: Role,
    val joinedAt: Instant,
)

/** A pending invitation. Only the hash of the token is stored; the raw token is in the invite link. */
data class Invite(
    val tokenHash: String,
    val createdBy: UserId,
    val createdAt: Instant,
    val expiresAt: Instant,
)

/**
 * A container of lists that is visible to its [members] only (see doc/accounts_and_sharing.md).
 * Every user has exactly one [personal] space that can't be shared, renamed or left; its [name] is empty
 * and clients show a translated label.
 */
data class Space(
    val id: SpaceId,
    val name: String,
    val personal: Boolean,
    val createdAt: Instant,
    val members: List<Membership>,
    val invites: List<Invite> = emptyList(),
    val lists: List<BucketList> = emptyList(),
) {
    fun isMember(userId: UserId): Boolean = members.any { it.userId == userId }

    fun roleOf(userId: UserId): Role? = members.firstOrNull { it.userId == userId }?.role

    fun rename(newName: String): Space {
        requireShared("rename")
        return copy(name = validName(newName))
    }

    fun addInvite(invite: Invite, now: Instant): Space {
        requireShared("invite")
        return copy(invites = activeInvites(now) + invite)
    }

    fun findInvite(tokenHash: String, now: Instant): Invite? =
        activeInvites(now).firstOrNull { it.tokenHash == tokenHash }

    /** Joins via an invite, which is used up by it (single use). */
    fun acceptInvite(tokenHash: String, userId: UserId, now: Instant): Space {
        val invite = findInvite(tokenHash, now)
            ?: throw SpaceException(SpaceError.INVITE_NOT_FOUND, "Invite not found or expired")
        if (isMember(userId)) {
            throw SpaceException(SpaceError.ALREADY_MEMBER, "User ${userId.value} is already a member")
        }
        return copy(
            members = members + Membership(userId, Role.MEMBER, now),
            invites = activeInvites(now) - invite,
        )
    }

    /**
     * Removes [userId] from the space. An owner hands the space over to [newOwnerId] first. Returns `null`
     * when the last member left, which means the space is to be deleted.
     */
    fun leave(userId: UserId, newOwnerId: UserId?): Space? {
        requireShared("leave")
        val remaining = members.filterNot { it.userId == userId }
        if (remaining.isEmpty()) return null
        if (roleOf(userId) != Role.OWNER) return copy(members = remaining)

        if (newOwnerId == null) {
            throw SpaceException(SpaceError.NEW_OWNER_REQUIRED, "The owner must choose a new owner before leaving")
        }
        if (remaining.none { it.userId == newOwnerId }) {
            throw SpaceException(SpaceError.INVALID_NEW_OWNER, "${newOwnerId.value} is not another member")
        }
        return copy(members = remaining.map { if (it.userId == newOwnerId) it.copy(role = Role.OWNER) else it })
    }

    fun list(listId: ListId): BucketList =
        lists.firstOrNull { it.id == listId }
            ?: throw SpaceException(SpaceError.LIST_NOT_FOUND, "No list ${listId.value} in space ${id.value}")

    fun addList(list: BucketList): Space = copy(lists = lists + list)

    fun replaceList(list: BucketList): Space {
        list(list.id)
        return copy(lists = lists.map { if (it.id == list.id) list else it })
    }

    fun removeList(listId: ListId): Space {
        list(listId)
        return copy(lists = lists.filterNot { it.id == listId })
    }

    /**
     * Moves [listId] directly after [afterListId], or to the top if it is `null`. Sent as intent, like
     * moving an item, so a concurrent change by someone else isn't lost (doc/sync.md, "Reorder").
     */
    fun moveList(listId: ListId, afterListId: ListId?): Space {
        val moved = list(listId)
        if (afterListId == listId) return this
        val rest = lists.filterNot { it.id == listId }
        val insertAt = if (afterListId == null) 0 else rest.indexOfFirst { it.id == afterListId } + 1
        if (insertAt == 0 && afterListId != null) {
            throw SpaceException(SpaceError.LIST_NOT_FOUND, "No list ${afterListId.value} in space ${id.value}")
        }
        return copy(lists = rest.subList(0, insertAt) + moved + rest.subList(insertAt, rest.size))
    }

    fun imageIds(): List<ImageId> = lists.flatMap { it.imageIds() }

    /** Every user referenced by this space, for resolving display names. */
    fun referencedUsers(): Set<UserId> {
        val fromLists = lists.flatMap { list ->
            listOf(list.createdBy, list.updatedBy) + list.items.flatMap { listOfNotNull(it.createdBy, it.updatedBy, it.doneBy) }
        }
        return (members.map { it.userId } + invites.map { it.createdBy } + fromLists).toSet()
    }

    private fun activeInvites(now: Instant): List<Invite> = invites.filter { it.expiresAt.isAfter(now) }

    private fun requireShared(action: String) {
        if (personal) throw SpaceException(SpaceError.PERSONAL_SPACE, "Can't $action a personal space")
    }

    companion object {
        const val MAX_NAME = 50

        fun personal(id: SpaceId, owner: UserId, now: Instant): Space =
            Space(id = id, name = "", personal = true, createdAt = now, members = listOf(Membership(owner, Role.OWNER, now)))

        fun shared(id: SpaceId, name: String, owner: UserId, now: Instant): Space =
            Space(
                id = id, name = validName(name), personal = false, createdAt = now,
                members = listOf(Membership(owner, Role.OWNER, now)),
            )

        private fun validName(name: String): String {
            val trimmed = name.trim()
            requireValid(trimmed.length in 1..MAX_NAME, SpaceError.INVALID_SPACE_NAME, "space name")
            return trimmed
        }
    }
}
