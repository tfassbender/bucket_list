package com.tfassbender.bucketlist.ui.item

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.bucketlist.AppContainer
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.remote.ItemDetail
import com.tfassbender.bucketlist.data.remote.ItemFields
import com.tfassbender.bucketlist.data.remote.conflictCurrent
import com.tfassbender.bucketlist.data.remote.errorOrNull
import com.tfassbender.bucketlist.data.repo.ItemKey
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.sync.AutoSavedDraft
import com.tfassbender.bucketlist.sync.Changes
import com.tfassbender.bucketlist.sync.DraftAdapter
import com.tfassbender.bucketlist.sync.FieldCodec
import com.tfassbender.bucketlist.sync.itemChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The form keeps optional text fields as "" so inputs stay controlled; they are sent as null (useItemEditor.ts). */
data class ItemDraft(
    val title: String,
    val notes: String,
    val tags: List<String>,
    val targetDate: String,
    val link: String,
    val location: String,
)

fun toItemDraft(item: Item) = ItemDraft(item.title, item.notes.orEmpty(), item.tags, item.targetDate.orEmpty(), item.link.orEmpty(), item.location.orEmpty())

fun toItemFields(draft: ItemDraft) = ItemFields(
    title = draft.title.trim(),
    notes = Format.emptyToNull(draft.notes),
    tags = draft.tags,
    targetDate = Format.emptyToNull(draft.targetDate),
    link = Format.emptyToNull(draft.link),
    location = Format.emptyToNull(draft.location),
)

@Suppress("UNCHECKED_CAST")
val ITEM_DRAFT_CODEC = FieldCodec<ItemDraft>(
    values = { listOf(it.title, it.notes, it.tags, it.targetDate, it.link, it.location) },
    fromValues = { ItemDraft(it[0] as String, it[1] as String, it[2] as List<String>, it[3] as String, it[4] as String, it[5] as String) },
)

/** A photo being prepared and uploaded; failed ones keep their tile with the error until dismissed. */
data class PendingUpload(val key: Int, val uri: Uri, val error: ApiError? = null)

/** The item page (ItemPage.tsx): all details, edit mode with autosave, photos. */
class ItemViewModel(private val container: AppContainer, val key: ItemKey, openedFromAdd: Boolean) : ViewModel() {
    private val repository = container.repository

    val detail: StateFlow<ItemDetail?> = repository.item(key).stateIn(viewModelScope, SharingStarted.Eagerly, repository.cachedItem(key))
    val loadError = MutableStateFlow<ApiError?>(null)
    val actionError = MutableStateFlow<ApiError?>(null)

    private val _editing = MutableStateFlow(openedFromAdd)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()

    private val _changes = MutableStateFlow(Changes.NONE)
    val changes: StateFlow<Changes> = _changes.asStateFlow()

    private val _editor = MutableStateFlow<AutoSavedDraft<Item, ItemDraft>?>(null)
    val editor: StateFlow<AutoSavedDraft<Item, ItemDraft>?> = _editor.asStateFlow()

    private val _uploads = MutableStateFlow<List<PendingUpload>>(emptyList())
    val uploads: StateFlow<List<PendingUpload>> = _uploads.asStateFlow()
    private val uploadQueue = Mutex()
    private var nextUploadKey = 0

    init {
        viewModelScope.launch {
            val first = detail.filterNotNull().first()
            _editor.value = AutoSavedDraft(viewModelScope, toItemDraft(first.item), first.item.version, ITEM_DRAFT_CODEC, ItemDraftAdapter())
            detail.collect { d -> if (d != null) _editor.value?.onServer(toItemDraft(d.item), d.item.version) }
        }
    }

    private inner class ItemDraftAdapter : DraftAdapter<Item, ItemDraft> {
        override suspend fun send(fields: ItemDraft, baseVersion: Long) = repository.updateItem(key, baseVersion, toItemFields(fields))
        override fun toFields(entity: Item) = toItemDraft(entity)
        override fun version(entity: Item) = entity.version
        override fun updatedBy(entity: Item) = entity.updatedBy
        override fun conflictCurrent(error: ApiError) = error.conflictCurrent(Item.serializer())
        override fun canSave(fields: ItemDraft) = fields.title.isNotBlank()
    }

    fun refresh() {
        viewModelScope.launch {
            val before = repository.cachedItem(key)
            when (val result = repository.refreshItem(key)) {
                is ApiResult.Success -> {
                    loadError.value = null
                    val me = container.auth.me.value?.userId.orEmpty()
                    if (before != null && before != result.value) {
                        val found = itemChanges(before.item, result.value.item, me)
                        if (!found.isEmpty) _changes.value += found
                    }
                }
                is ApiResult.Failure -> loadError.value = result.error
            }
        }
    }

    fun dismissChanges() {
        _changes.value = Changes.NONE
    }

    fun startEditing() {
        _editing.value = true
    }

    /** Changes are saved automatically; "Fertig" only saves what is still pending and leaves edit mode. */
    fun finishEditing() {
        viewModelScope.launch { if (_editor.value?.flush() != false) _editing.value = false }
    }

    fun flushInBackground() {
        val editor = _editor.value ?: return
        if (editor.state.value.dirty) container.appScope.launch { editor.flush() }
    }

    fun update(transform: (ItemDraft) -> ItemDraft) {
        _editor.value?.update(transform)
    }

    fun keepMine() {
        viewModelScope.launch { _editor.value?.keepMine() }
    }

    /** Check-off is sent at once ("intent", no version check). */
    fun setDone(done: Boolean) {
        val item = detail.value?.item ?: return
        actionError.value = null
        viewModelScope.launch { actionError.value = repository.setDone(key, item, done).errorOrNull() }
    }

    suspend fun delete(): ApiResult<Unit> = repository.deleteItem(key)

    suspend fun removeImage(imageId: String): ApiResult<Item> = repository.removeImage(key, imageId)

    /** Room for more photos (at most 20 per item, Item.MAX_IMAGES in the backend). */
    fun room(): Int = MAX_IMAGES_PER_ITEM - (detail.value?.item?.images?.size ?: 0) - _uploads.value.size

    /** Uploads the photos one after another; returns false if some were skipped because of the limit. */
    fun addPhotos(uris: List<Uri>): Boolean {
        val room = room()
        uris.take(maxOf(0, room)).forEach { uri ->
            val upload = PendingUpload(nextUploadKey++, uri)
            _uploads.update { it + upload }
            viewModelScope.launch { uploadQueue.withLock { send(upload) } }
        }
        return uris.size <= room
    }

    private suspend fun send(upload: PendingUpload) {
        val prepared = try {
            container.imagePreparer.prepare(upload.uri)
        } catch (e: Exception) {
            failUpload(upload, ApiError.Server(0, "IMAGE_UNREADABLE", null))
            return
        }
        when (val result = repository.addImage(key, prepared.image, prepared.thumbnail)) {
            is ApiResult.Success -> dismissUpload(upload)
            is ApiResult.Failure -> failUpload(upload, result.error)
        }
    }

    private fun failUpload(upload: PendingUpload, error: ApiError) {
        _uploads.update { all -> all.map { if (it.key == upload.key) it.copy(error = error) else it } }
    }

    fun dismissUpload(upload: PendingUpload) {
        _uploads.update { all -> all.filter { it.key != upload.key } }
    }

    companion object {
        const val MAX_IMAGES_PER_ITEM = 20
    }
}
