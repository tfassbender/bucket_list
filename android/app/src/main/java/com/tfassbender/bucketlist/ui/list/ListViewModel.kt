package com.tfassbender.bucketlist.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.bucketlist.AppContainer
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.BucketList
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.remote.ListDetail
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.data.remote.SpaceSummary
import com.tfassbender.bucketlist.data.remote.conflictCurrent
import com.tfassbender.bucketlist.data.remote.map
import com.tfassbender.bucketlist.data.remote.onSuccess
import com.tfassbender.bucketlist.data.repo.ItemKey
import com.tfassbender.bucketlist.data.repo.ListKey
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.sync.AutoSavedDraft
import com.tfassbender.bucketlist.sync.Changes
import com.tfassbender.bucketlist.sync.DraftAdapter
import com.tfassbender.bucketlist.sync.FieldCodec
import com.tfassbender.bucketlist.sync.listChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The list's own fields in the form: an optional description is "" so the input stays controlled. */
fun toListFields(list: BucketList) = ListFields(list.title, list.description.orEmpty(), list.icon, list.color)

val LIST_FIELDS_CODEC = FieldCodec<ListFields>(
    values = { listOf(it.title, it.description, it.icon, it.color) },
    fromValues = { ListFields(it[0] as String, it[1] as String?, it[2] as String, it[3] as String) },
)

/** The list page (ListPage.tsx): items, check-off, edit mode with quick add, reorder and the list's settings. */
class ListViewModel(private val container: AppContainer, val key: ListKey, startEditing: Boolean) : ViewModel() {
    private val repository = container.repository

    val detail: StateFlow<ListDetail?> = repository.list(key).stateIn(viewModelScope, SharingStarted.Eagerly, repository.cachedList(key))
    val loadError = MutableStateFlow<ApiError?>(null)
    /** Errors of item actions (check-off, reorder, add). */
    val actionError = MutableStateFlow<ApiError?>(null)

    private val _editing = MutableStateFlow(startEditing)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()

    /** What others changed since the user last saw the list; shown until dismissed (doc/sync.md). */
    private val _changes = MutableStateFlow(Changes.NONE)
    val changes: StateFlow<Changes> = _changes.asStateFlow()

    private val _settings = MutableStateFlow<AutoSavedDraft<BucketList, ListFields>?>(null)
    val settings: StateFlow<AutoSavedDraft<BucketList, ListFields>?> = _settings.asStateFlow()

    init {
        viewModelScope.launch {
            val first = detail.filterNotNull().first()
            _settings.value = AutoSavedDraft(viewModelScope, toListFields(first.list), first.list.version, LIST_FIELDS_CODEC, ListDraftAdapter())
            detail.collect { d -> if (d != null) _settings.value?.onServer(toListFields(d.list), d.list.version) }
        }
    }

    private inner class ListDraftAdapter : DraftAdapter<BucketList, ListFields> {
        override suspend fun send(fields: ListFields, baseVersion: Long): ApiResult<BucketList> =
            repository.updateList(key, baseVersion, fields.copy(description = Format.emptyToNull(fields.description.orEmpty()))).map { it.list }

        override fun toFields(entity: BucketList) = toListFields(entity)
        override fun version(entity: BucketList) = entity.version
        override fun updatedBy(entity: BucketList) = entity.updatedBy
        override fun conflictCurrent(error: ApiError) = error.conflictCurrent(BucketList.serializer())
        override fun canSave(fields: ListFields) = fields.title.isNotBlank()
    }

    fun refresh() {
        viewModelScope.launch {
            val before = repository.cachedList(key)
            when (val result = repository.refreshList(key)) {
                is ApiResult.Success -> {
                    loadError.value = null
                    val me = container.auth.me.value?.userId.orEmpty()
                    if (before != null && before != result.value) {
                        val found = listChanges(before.list, result.value.list, me)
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
        viewModelScope.launch {
            if (_settings.value?.flush() != false) _editing.value = false
        }
    }

    /** When leaving the page or the app: pending saves finish even after this ViewModel is gone. */
    fun flushInBackground() {
        val draft = _settings.value ?: return
        if (draft.state.value.dirty) container.appScope.launch { draft.flush() }
    }

    fun updateSettings(transform: (ListFields) -> ListFields) {
        _settings.value?.update(transform)
    }

    fun keepMine() {
        viewModelScope.launch { _settings.value?.keepMine() }
    }

    suspend fun add(title: String): ApiResult<Item> = repository.createItem(key, title)

    /** Optimistic; on an error the list is refetched (useItemActions.ts). */
    fun setDone(item: Item, done: Boolean) {
        actionError.value = null
        viewModelScope.launch {
            val result = repository.setDone(ItemKey(key.spaceId, key.listId, item.id), item, done)
            if (result is ApiResult.Failure) {
                actionError.value = result.error
                repository.refreshList(key)
            }
        }
    }

    fun move(itemId: String, afterItemId: String?) {
        actionError.value = null
        viewModelScope.launch {
            val result = repository.moveItem(key, itemId, afterItemId)
            if (result is ApiResult.Failure) {
                actionError.value = result.error
                repository.refreshList(key)
            }
        }
    }

    suspend fun removeItem(itemId: String): ApiResult<Unit> = repository.deleteItem(ItemKey(key.spaceId, key.listId, itemId))

    suspend fun deleteList(): ApiResult<Unit> = repository.deleteList(key)

    suspend fun moveTargets(): List<SpaceSummary> {
        repository.refreshSpaces()
        return repository.spaces.value.orEmpty().filter { it.id != key.spaceId }
    }

    /** The follow-ups run in the app scope: the caller navigates away at once, which ends this page's scopes. */
    suspend fun moveList(targetSpaceId: String): ApiResult<ListDetail> = repository.moveList(key, targetSpaceId).onSuccess {
        container.appScope.launch {
            container.preferences.setCurrentSpaceId(it.spaceId)
            repository.refreshSpaces()
        }
    }
}
