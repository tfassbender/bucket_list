package com.tfassbender.bucketlist.data.remote

import kotlinx.serialization.Serializable

// The REST contract of doc/api.md, written by hand (doc/tech_stack.md, "Android app"). Mirrors
// frontend/src/api/types.ts; keep both in sync with the backend's rest package.

@Serializable
data class Me(
    val userId: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean = true,
    val language: String? = null,
    val theme: String? = null,
)

@Serializable
data class AuthResponse(
    val userId: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean = true,
    val language: String? = null,
    val theme: String? = null,
    /** null while the email still needs to be verified. */
    val token: String? = null,
) {
    fun toMe() = Me(userId, email, displayName, emailVerified, language, theme)
}

@Serializable
data class AuthConfig(val emailDisabled: Boolean = false)

@Serializable
data class Member(val userId: String, val displayName: String, val role: String) {
    val isOwner: Boolean get() = role == ROLE_OWNER

    companion object {
        const val ROLE_OWNER = "OWNER"
    }
}

@Serializable
data class SpaceSummary(
    val id: String,
    val name: String,
    val personal: Boolean,
    val myRole: String,
    val members: List<Member> = emptyList(),
    val listCount: Int = 0,
    val itemCount: Int = 0,
    val doneCount: Int = 0,
)

@Serializable
data class ListSummary(
    val id: String,
    val title: String,
    val description: String? = null,
    val icon: String,
    val color: String,
    val version: Long,
    val itemCount: Int = 0,
    val doneCount: Int = 0,
    val createdBy: String,
    val createdAt: String,
    val updatedBy: String,
    val updatedAt: String,
)

@Serializable
data class SpaceDetail(
    val id: String,
    val name: String,
    val personal: Boolean,
    val myRole: String,
    val members: List<Member> = emptyList(),
    val lists: List<ListSummary> = emptyList(),
    /** userId -> display name of everyone referenced by createdBy/updatedBy/doneBy. */
    val people: Map<String, String> = emptyMap(),
)

/** The URLs are signed, relative to the server and expire after about a day (doc/design.md, "Images"). */
@Serializable
data class ItemImage(
    val id: String,
    val url: String,
    val thumbnailUrl: String,
    val createdBy: String,
    val createdAt: String,
)

@Serializable
data class Item(
    val id: String,
    val title: String,
    val notes: String? = null,
    val done: Boolean = false,
    val doneAt: String? = null,
    val doneBy: String? = null,
    val tags: List<String> = emptyList(),
    /** A local date, `2027-06-30`. */
    val targetDate: String? = null,
    val link: String? = null,
    val location: String? = null,
    val images: List<ItemImage> = emptyList(),
    val version: Long,
    val createdBy: String,
    val createdAt: String,
    val updatedBy: String,
    val updatedAt: String,
)

@Serializable
data class BucketList(
    val id: String,
    val title: String,
    val description: String? = null,
    val icon: String,
    val color: String,
    val version: Long,
    val itemCount: Int = 0,
    val doneCount: Int = 0,
    val createdBy: String,
    val createdAt: String,
    val updatedBy: String,
    val updatedAt: String,
    /** In display order. */
    val items: List<Item> = emptyList(),
)

@Serializable
data class ListDetail(
    val spaceId: String,
    val spaceName: String,
    val spacePersonal: Boolean,
    val list: BucketList,
    val people: Map<String, String> = emptyMap(),
)

@Serializable
data class ItemDetail(
    val spaceId: String,
    val spaceName: String,
    val listId: String,
    val listTitle: String,
    val listIcon: String,
    val listColor: String,
    val item: Item,
    val people: Map<String, String> = emptyMap(),
)

@Serializable
data class InviteCreated(val token: String, val expiresAt: String)

@Serializable
data class InvitePreview(
    val spaceId: String,
    val spaceName: String,
    val invitedBy: String,
    val expiresAt: String,
    val alreadyMember: Boolean = false,
)

/** The editable fields of a list (create and versioned update). */
@Serializable
data class ListFields(val title: String, val description: String?, val icon: String, val color: String)

/** The editable fields of an item (versioned update). */
@Serializable
data class ItemFields(
    val title: String,
    val notes: String?,
    val tags: List<String>,
    val targetDate: String?,
    val link: String?,
    val location: String?,
)

// --- Request bodies ---------------------------------------------------------------------------

@Serializable data class LoginRequest(val email: String, val password: String)
@Serializable data class RegisterRequest(val email: String, val displayName: String, val password: String, val language: String)
@Serializable data class EmailRequest(val email: String)
@Serializable data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)
@Serializable data class LanguageRequest(val language: String)
@Serializable data class ThemeRequest(val theme: String)
@Serializable data class DisplayNameRequest(val displayName: String)
@Serializable data class NameRequest(val name: String)
@Serializable data class LeaveRequest(val newOwnerId: String?)
@Serializable data class UpdateListRequest(val baseVersion: Long, val title: String, val description: String?, val icon: String, val color: String)
@Serializable data class MoveListRequest(val targetSpaceId: String)
@Serializable data class ReorderListRequest(val afterListId: String?)
@Serializable data class CreateItemRequest(val title: String)
@Serializable
data class UpdateItemRequest(
    val baseVersion: Long,
    val title: String,
    val notes: String?,
    val tags: List<String>,
    val targetDate: String?,
    val link: String?,
    val location: String?,
)
@Serializable data class DoneRequest(val done: Boolean)
@Serializable data class MoveItemRequest(val afterItemId: String?)
