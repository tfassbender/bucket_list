package com.tfassbender.bucketlist.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.bucketlist.AppContainer
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.ListDetail
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.data.remote.SpaceDetail
import com.tfassbender.bucketlist.data.remote.SpaceSummary
import com.tfassbender.bucketlist.data.remote.errorOrNull
import com.tfassbender.bucketlist.data.remote.onSuccess
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The home page (HomePage.tsx): one space at a time, its progress and its lists. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    private val preferences = container.preferences

    val spaces: StateFlow<List<SpaceSummary>?> = repository.spaces

    /** The remembered space if the user is still a member, else the personal space (useCurrentSpace.ts). */
    val current: StateFlow<SpaceSummary?> = combine(repository.spaces, preferences.currentSpaceId) { spaces, selected ->
        spaces?.firstOrNull { it.id == selected } ?: spaces?.firstOrNull { it.personal } ?: spaces?.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val space: StateFlow<SpaceDetail?> = current.map { it?.id }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.space(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val spacesError = MutableStateFlow<ApiError?>(null)
    val spaceError = MutableStateFlow<ApiError?>(null)
    /** A failed reorder (the space is refetched then). */
    val reorderError = MutableStateFlow<ApiError?>(null)

    init {
        // A newly selected space is fetched right away.
        viewModelScope.launch {
            current.filterNotNull().map { it.id }.distinctUntilChanged().collect { refreshSpace(it) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            spacesError.value = repository.refreshSpaces().errorOrNull()
            current.value?.let { refreshSpace(it.id) }
        }
    }

    private suspend fun refreshSpace(spaceId: String) {
        spaceError.value = repository.refreshSpace(spaceId).errorOrNull()
    }

    fun select(spaceId: String) {
        viewModelScope.launch { preferences.setCurrentSpaceId(spaceId) }
    }

    /** Applied to the cached space at once ("intent" operation, doc/sync.md); an error refetches. */
    fun reorder(spaceId: String, listId: String, afterListId: String?) {
        reorderError.value = null
        viewModelScope.launch {
            val result = repository.reorderList(spaceId, listId, afterListId)
            if (result is ApiResult.Failure) {
                reorderError.value = result.error
                refreshSpace(spaceId)
            }
        }
    }

    suspend fun createSpace(name: String): ApiResult<SpaceDetail> = repository.createSpace(name).onSuccess {
        preferences.setCurrentSpaceId(it.id)
        repository.refreshSpaces()
    }

    suspend fun createList(spaceId: String, fields: ListFields): ApiResult<ListDetail> = repository.createList(spaceId, fields)
}
