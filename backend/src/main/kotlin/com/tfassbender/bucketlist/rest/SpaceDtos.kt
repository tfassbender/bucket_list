package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.auth.model.UserId
import com.tfassbender.bucketlist.image.ImageUrlSigner
import com.tfassbender.bucketlist.image.model.ImageSize
import com.tfassbender.bucketlist.space.model.BucketList
import com.tfassbender.bucketlist.space.model.Item
import com.tfassbender.bucketlist.space.model.ItemFields
import com.tfassbender.bucketlist.space.model.ItemImage
import com.tfassbender.bucketlist.space.model.ListFields
import com.tfassbender.bucketlist.space.model.Space
import java.time.Instant
import java.time.LocalDate

// ---- Requests (defaults, so a missing field reaches the model validation instead of failing to parse) ----

data class SpaceNameRequestDto(val name: String = "")

data class LeaveSpaceRequestDto(val newOwnerId: String? = null)

data class ListRequestDto(
    val baseVersion: Long? = null,
    val title: String = "",
    val description: String? = null,
    val icon: String = "",
    val color: String = "",
) {
    fun toFields() = ListFields(title, description, icon, color)
}

data class MoveListRequestDto(val targetSpaceId: String = "")

data class ReorderListRequestDto(val afterListId: String? = null)

data class ItemRequestDto(
    val baseVersion: Long? = null,
    val title: String = "",
    val notes: String? = null,
    val tags: List<String>? = null,
    val targetDate: LocalDate? = null,
    val link: String? = null,
    val location: String? = null,
) {
    fun toFields() = ItemFields(title, notes, tags.orEmpty(), targetDate, link, location)
}

data class DoneRequestDto(val done: Boolean = false)

data class MoveItemRequestDto(val afterItemId: String? = null)

// ---- Responses ----------------------------------------------------------------------------------------

data class MemberDto(val userId: String, val displayName: String, val role: String)

data class SpaceSummaryDto(
    val id: String,
    val name: String,
    val personal: Boolean,
    val myRole: String,
    val members: List<MemberDto>,
    val listCount: Int,
    val itemCount: Int,
    val doneCount: Int,
)

data class SpaceDetailDto(
    val id: String,
    val name: String,
    val personal: Boolean,
    val myRole: String,
    val members: List<MemberDto>,
    val lists: List<ListSummaryDto>,
    val people: Map<String, String>,
)

data class ListSummaryDto(
    val id: String,
    val title: String,
    val description: String?,
    val icon: String,
    val color: String,
    val version: Long,
    val itemCount: Int,
    val doneCount: Int,
    val createdBy: String,
    val createdAt: Instant,
    val updatedBy: String,
    val updatedAt: Instant,
)

data class ListDto(
    val id: String,
    val title: String,
    val description: String?,
    val icon: String,
    val color: String,
    val version: Long,
    val itemCount: Int,
    val doneCount: Int,
    val createdBy: String,
    val createdAt: Instant,
    val updatedBy: String,
    val updatedAt: Instant,
    val items: List<ItemDto>,
)

data class ListDetailDto(
    val spaceId: String,
    val spaceName: String,
    val spacePersonal: Boolean,
    val list: ListDto,
    val people: Map<String, String>,
)

data class ItemDto(
    val id: String,
    val title: String,
    val notes: String?,
    val done: Boolean,
    val doneAt: Instant?,
    val doneBy: String?,
    val tags: List<String>,
    val targetDate: LocalDate?,
    val link: String?,
    val location: String?,
    val images: List<ItemImageDto>,
    val version: Long,
    val createdBy: String,
    val createdAt: Instant,
    val updatedBy: String,
    val updatedAt: Instant,
)

/** [url] and [thumbnailUrl] are signed and expire (doc/design.md, "Images"); they need no bearer token. */
data class ItemImageDto(
    val id: String,
    val url: String,
    val thumbnailUrl: String,
    val createdBy: String,
    val createdAt: Instant,
)

data class ItemDetailDto(
    val spaceId: String,
    val spaceName: String,
    val listId: String,
    val listTitle: String,
    val listIcon: String,
    val listColor: String,
    val item: ItemDto,
    val people: Map<String, String>,
)

data class CreatedInviteDto(val token: String, val expiresAt: Instant)

data class InvitePreviewDto(
    val spaceId: String,
    val spaceName: String,
    val invitedBy: String,
    val expiresAt: Instant,
    val alreadyMember: Boolean,
)

// ---- Mapping ------------------------------------------------------------------------------------------

fun Space.toSummaryDto(me: UserId, names: Map<UserId, String>) = SpaceSummaryDto(
    id = id.value, name = name, personal = personal, myRole = roleOf(me)?.name.orEmpty(),
    members = memberDtos(names), listCount = lists.size,
    itemCount = lists.sumOf { it.items.size }, doneCount = lists.sumOf { it.doneCount },
)

fun Space.toDetailDto(me: UserId, names: Map<UserId, String>) = SpaceDetailDto(
    id = id.value, name = name, personal = personal, myRole = roleOf(me)?.name.orEmpty(),
    members = memberDtos(names), lists = lists.map { it.toSummaryDto() }, people = names.toPeople(),
)

fun BucketList.toSummaryDto() = ListSummaryDto(
    id.value, title, description, icon, color, version, items.size, doneCount,
    createdBy.value, createdAt, updatedBy.value, updatedAt,
)

fun BucketList.toDto(signer: ImageUrlSigner) = ListDto(
    id.value, title, description, icon, color, version, items.size, doneCount,
    createdBy.value, createdAt, updatedBy.value, updatedAt, items.map { it.toDto(signer) },
)

fun Item.toDto(signer: ImageUrlSigner) = ItemDto(
    id.value, title, notes, done, doneAt, doneBy?.value, tags, targetDate, link, location,
    images.map { it.toDto(signer) }, version, createdBy.value, createdAt, updatedBy.value, updatedAt,
)

fun ItemImage.toDto(signer: ImageUrlSigner) = ItemImageDto(
    id.value, signer.url(id.value, ImageSize.FULL), signer.url(id.value, ImageSize.THUMB), createdBy.value, createdAt,
)

fun Map<UserId, String>.toPeople(): Map<String, String> = mapKeys { it.key.value }

private fun Space.memberDtos(names: Map<UserId, String>): List<MemberDto> =
    members.map { MemberDto(it.userId.value, names[it.userId].orEmpty(), it.role.name) }
