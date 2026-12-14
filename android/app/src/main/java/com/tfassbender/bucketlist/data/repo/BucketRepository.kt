package com.tfassbender.bucketlist.data.repo

import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.BucketList
import com.tfassbender.bucketlist.data.remote.BucketListApi
import com.tfassbender.bucketlist.data.remote.CreateItemRequest
import com.tfassbender.bucketlist.data.remote.DoneRequest
import com.tfassbender.bucketlist.data.remote.InviteCreated
import com.tfassbender.bucketlist.data.remote.InvitePreview
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.remote.ItemDetail
import com.tfassbender.bucketlist.data.remote.ItemFields
import com.tfassbender.bucketlist.data.remote.LeaveRequest
import com.tfassbender.bucketlist.data.remote.ListDetail
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.data.remote.MoveItemRequest
import com.tfassbender.bucketlist.data.remote.MoveListRequest
import com.tfassbender.bucketlist.data.remote.NameRequest
import com.tfassbender.bucketlist.data.remote.ReorderListRequest
import com.tfassbender.bucketlist.data.remote.SpaceDetail
import com.tfassbender.bucketlist.data.remote.SpaceSummary
import com.tfassbender.bucketlist.data.remote.UpdateItemRequest
import com.tfassbender.bucketlist.data.remote.UpdateListRequest
import com.tfassbender.bucketlist.data.remote.apiCall
import com.tfassbender.bucketlist.data.remote.apiCallNoContent
import com.tfassbender.bucketlist.data.remote.onSuccess
import com.tfassbender.bucketlist.domain.moveAfter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

data class ListKey(val spaceId: String, val listId: String)
data class ItemKey(val spaceId: String, val listId: String, val itemId: String)

/**
 * Spaces, lists and items (doc/api.md) with an in-memory cache, like TanStack Query in the web app: a page
 * shows the cached data at once and refetches it whenever it is entered or the app comes back
 * (doc/sync.md, "Pulling changes"). Optimistic changes ("intent" operations) are applied to the cache
 * directly. There is no offline mode: failed requests are reported, nothing is queued.
 */
class BucketRepository(private val api: () -> BucketListApi) {

    private val _spaces = MutableStateFlow<List<SpaceSummary>?>(null)
    val spaces: StateFlow<List<SpaceSummary>?> = _spaces.asStateFlow()

    private val spaceDetails = MutableStateFlow<Map<String, SpaceDetail>>(emptyMap())
    private val lists = MutableStateFlow<Map<ListKey, ListDetail>>(emptyMap())
    private val items = MutableStateFlow<Map<ItemKey, ItemDetail>>(emptyMap())

    /** Everything belongs to one account: dropped on logout. */
    fun clear() {
        _spaces.value = null
        spaceDetails.value = emptyMap()
        lists.value = emptyMap()
        items.value = emptyMap()
    }

    fun space(spaceId: String): Flow<SpaceDetail?> = spaceDetails.map { it[spaceId] }.distinctUntilChanged()
    fun cachedSpace(spaceId: String): SpaceDetail? = spaceDetails.value[spaceId]
    fun list(key: ListKey): Flow<ListDetail?> = lists.map { it[key] }.distinctUntilChanged()
    fun cachedList(key: ListKey): ListDetail? = lists.value[key]
    fun item(key: ItemKey): Flow<ItemDetail?> = items.map { it[key] }.distinctUntilChanged()
    fun cachedItem(key: ItemKey): ItemDetail? = items.value[key]

    // --- Spaces ---

    suspend fun refreshSpaces(): ApiResult<List<SpaceSummary>> = apiCall { api().spaces() }.onSuccess { _spaces.value = it }

    suspend fun refreshSpace(spaceId: String): ApiResult<SpaceDetail> = apiCall { api().space(spaceId) }.onSuccess(::storeSpace)

    suspend fun createSpace(name: String): ApiResult<SpaceDetail> = apiCall { api().createSpace(NameRequest(name)) }.onSuccess(::storeSpace)

    suspend fun renameSpace(spaceId: String, name: String): ApiResult<SpaceDetail> =
        apiCall { api().renameSpace(spaceId, NameRequest(name)) }.onSuccess(::storeSpace)

    suspend fun leaveSpace(spaceId: String, newOwnerId: String?): ApiResult<Unit> =
        apiCallNoContent { api().leaveSpace(spaceId, LeaveRequest(newOwnerId)) }.onSuccess {
            spaceDetails.update { it - spaceId }
            lists.update { all -> all.filterKeys { it.spaceId != spaceId } }
            items.update { all -> all.filterKeys { it.spaceId != spaceId } }
        }

    suspend fun createInvite(spaceId: String): ApiResult<InviteCreated> = apiCall { api().createInvite(spaceId) }

    suspend fun previewInvite(token: String): ApiResult<InvitePreview> = apiCall { api().previewInvite(token) }

    suspend fun acceptInvite(token: String): ApiResult<SpaceDetail> = apiCall { api().acceptInvite(token) }.onSuccess(::storeSpace)

    private fun storeSpace(space: SpaceDetail) {
        spaceDetails.update { it + (space.id to space) }
    }

    // --- Lists ---

    suspend fun createList(spaceId: String, fields: ListFields): ApiResult<ListDetail> =
        apiCall { api().createList(spaceId, fields) }.onSuccess(::storeList)

    suspend fun refreshList(key: ListKey): ApiResult<ListDetail> = apiCall { api().list(key.spaceId, key.listId) }.onSuccess(::storeList)

    suspend fun updateList(key: ListKey, baseVersion: Long, fields: ListFields): ApiResult<ListDetail> =
        apiCall { api().updateList(key.spaceId, key.listId, UpdateListRequest(baseVersion, fields.title, fields.description, fields.icon, fields.color)) }
            .onSuccess(::storeList)

    suspend fun deleteList(key: ListKey): ApiResult<Unit> = apiCallNoContent { api().deleteList(key.spaceId, key.listId) }.onSuccess {
        lists.update { it - key }
        spaceDetails.update { all -> all[key.spaceId]?.let { all + (key.spaceId to it.copy(lists = it.lists.filter { l -> l.id != key.listId })) } ?: all }
    }

    suspend fun moveList(key: ListKey, targetSpaceId: String): ApiResult<ListDetail> =
        apiCall { api().moveList(key.spaceId, key.listId, MoveListRequest(targetSpaceId)) }.onSuccess {
            lists.update { all -> all - key }
            storeList(it)
        }

    /** Applied to the cached space at once; the caller refetches on an error (doc/sync.md, "Reorder"). */
    suspend fun reorderList(spaceId: String, listId: String, afterListId: String?): ApiResult<Unit> {
        spaceDetails.update { all ->
            val space = all[spaceId] ?: return@update all
            all + (spaceId to space.copy(lists = moveAfter(space.lists, listId, afterListId) { it.id }))
        }
        return apiCallNoContent { api().reorderList(spaceId, listId, ReorderListRequest(afterListId)) }
    }

    private fun storeList(detail: ListDetail) {
        lists.update { it + (ListKey(detail.spaceId, detail.list.id) to detail) }
    }

    /** Applies an optimistic or confirmed change to the cached list, keeping its counts in step (listCache.ts). */
    private fun updateCachedList(key: ListKey, change: (BucketList) -> BucketList) {
        lists.update { all ->
            val detail = all[key] ?: return@update all
            val list = change(detail.list)
            all + (key to detail.copy(list = list.copy(itemCount = list.items.size, doneCount = list.items.count { it.done })))
        }
    }

    private fun replaceItem(key: ListKey, item: Item) =
        updateCachedList(key) { list -> list.copy(items = list.items.map { if (it.id == item.id) item else it }) }

    // --- Items ---

    suspend fun createItem(key: ListKey, title: String): ApiResult<Item> =
        apiCall { api().createItem(key.spaceId, key.listId, CreateItemRequest(title)) }.onSuccess { item ->
            updateCachedList(key) { it.copy(items = it.items + item) }
        }

    suspend fun refreshItem(key: ItemKey): ApiResult<ItemDetail> =
        apiCall { api().item(key.spaceId, key.listId, key.itemId) }.onSuccess { detail -> items.update { it + (key to detail) } }

    suspend fun updateItem(key: ItemKey, baseVersion: Long, fields: ItemFields): ApiResult<Item> =
        apiCall {
            api().updateItem(
                key.spaceId, key.listId, key.itemId,
                UpdateItemRequest(baseVersion, fields.title, fields.notes, fields.tags, fields.targetDate, fields.link, fields.location),
            )
        }.onSuccess { storeItem(key, it) }

    /** Check-off is applied optimistically ("intent", always applies on the server); the caller refetches on an error. */
    suspend fun setDone(key: ItemKey, item: Item, done: Boolean): ApiResult<Item> {
        val listKey = ListKey(key.spaceId, key.listId)
        replaceItem(listKey, item.copy(done = done))
        return apiCall { api().setDone(key.spaceId, key.listId, key.itemId, DoneRequest(done)) }.onSuccess { storeItem(key, it) }
    }

    /** Applied to the cached list at once; the caller refetches on an error. */
    suspend fun moveItem(key: ListKey, itemId: String, afterItemId: String?): ApiResult<Unit> {
        updateCachedList(key) { it.copy(items = moveAfter(it.items, itemId, afterItemId) { item -> item.id }) }
        return apiCallNoContent { api().moveItem(key.spaceId, key.listId, itemId, MoveItemRequest(afterItemId)) }
    }

    suspend fun deleteItem(key: ItemKey): ApiResult<Unit> = apiCallNoContent { api().deleteItem(key.spaceId, key.listId, key.itemId) }.onSuccess {
        items.update { it - key }
        updateCachedList(ListKey(key.spaceId, key.listId)) { list -> list.copy(items = list.items.filter { it.id != key.itemId }) }
    }

    suspend fun addImage(key: ItemKey, image: ByteArray, thumbnail: ByteArray): ApiResult<Item> {
        val jpeg = "image/jpeg".toMediaType()
        val imagePart = MultipartBody.Part.createFormData("image", "image.jpg", image.toRequestBody(jpeg))
        val thumbnailPart = MultipartBody.Part.createFormData("thumbnail", "thumbnail.jpg", thumbnail.toRequestBody(jpeg))
        return apiCall { api().addImage(key.spaceId, key.listId, key.itemId, imagePart, thumbnailPart) }.onSuccess { storeItem(key, it) }
    }

    suspend fun removeImage(key: ItemKey, imageId: String): ApiResult<Item> =
        apiCall { api().removeImage(key.spaceId, key.listId, key.itemId, imageId) }.onSuccess { storeItem(key, it) }

    /** A saved item goes into the item page's cache and the list page's cache. */
    private fun storeItem(key: ItemKey, item: Item) {
        items.update { all -> all[key]?.let { all + (key to it.copy(item = item)) } ?: all }
        replaceItem(ListKey(key.spaceId, key.listId), item)
    }
}
