package com.tfassbender.bucketlist.sync

import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SaveStatus { IDLE, PENDING, SAVING, SAVED, ERROR }

/** The user and someone else changed the same field; the dialog offers "keep mine" or "take theirs". */
data class Conflict<F>(val theirs: F, val theirsVersion: Long, val changedBy: String)

data class DraftState<F>(
    val draft: F,
    /** The server state the draft is based on, and its version (sent as `baseVersion`). */
    val base: F,
    val baseVersion: Long,
    val status: SaveStatus = SaveStatus.IDLE,
    val error: ApiError? = null,
    val conflict: Conflict<F>? = null,
) {
    val dirty: Boolean get() = draft != base
}

/** How a draft talks to the server and reads the saved entity (a list or an item). */
interface DraftAdapter<E, F> {
    /** Sends the fields with the given base version; also stores the result in the repository's cache. */
    suspend fun send(fields: F, baseVersion: Long): ApiResult<E>
    fun toFields(entity: E): F
    fun version(entity: E): Long
    fun updatedBy(entity: E): String
    /** The server's current entity from a 409 VERSION_CONFLICT error, or null for any other error. */
    fun conflictCurrent(error: ApiError): E?
    /** Autosave waits while this is false (e.g. an empty title while the user retypes it). */
    fun canSave(fields: F): Boolean
}

/**
 * A form draft on top of server data that saves itself (doc/sync.md, "Autosave"); the port of the web's
 * useDraft + useVersionedSave + useAutoSavedDraft.
 *
 * - While unchanged, the draft follows new server versions ([onServer]); once the user typed something it is
 *   never overwritten by a refetch.
 * - It saves [delayMs] after the last change; [flush] saves at once (leaving edit mode, the app going to the
 *   background, the screen going away). Saves never overlap.
 * - On 409 it merges automatically when both sides changed different fields; otherwise it pauses with a
 *   [Conflict] until [keepMine], [takeTheirs] or [dismissConflict].
 */
class AutoSavedDraft<E, F>(
    private val scope: CoroutineScope,
    initial: F,
    initialVersion: Long,
    private val codec: FieldCodec<F>,
    private val adapter: DraftAdapter<E, F>,
    private val delayMs: Long = 800,
) {
    private val _state = MutableStateFlow(DraftState(initial, initial, initialVersion))
    val state: StateFlow<DraftState<F>> = _state.asStateFlow()

    private val saveLock = Mutex()
    private var debounce: Job? = null

    /** New server data: taken over only when it's a new version and the user hasn't typed anything. */
    fun onServer(fields: F, version: Long) {
        _state.update { s -> if (!s.dirty && version != s.baseVersion) s.copy(draft = fields, base = fields, baseVersion = version) else s }
    }

    fun update(transform: (F) -> F) {
        _state.update { it.copy(draft = transform(it.draft)) }
        schedule()
    }

    /** Saves now (waiting for a running save first). Returns true when nothing is left unsaved. */
    suspend fun flush(): Boolean {
        debounce?.cancel()
        return saveLock.withLock { saveOnce() }
    }

    suspend fun keepMine() {
        val conflict = _state.value.conflict ?: return
        saveLock.withLock {
            val sent = _state.value.draft
            _state.update { it.copy(conflict = null, status = SaveStatus.SAVING) }
            when (val result = adapter.send(sent, conflict.theirsVersion)) {
                is ApiResult.Success -> markSaved(sent, sent, adapter.version(result.value))
                is ApiResult.Failure -> _state.update { it.copy(status = SaveStatus.ERROR, error = result.error) }
            }
        }
        schedule()
    }

    fun takeTheirs() {
        _state.update { s ->
            val conflict = s.conflict ?: return@update s
            s.copy(draft = conflict.theirs, base = conflict.theirs, baseVersion = conflict.theirsVersion, conflict = null, status = SaveStatus.IDLE)
        }
    }

    fun dismissConflict() {
        _state.update { it.copy(conflict = null) }
        schedule()
    }

    private fun schedule() {
        debounce?.cancel()
        val s = _state.value
        if (!s.dirty || s.conflict != null || !adapter.canSave(s.draft)) {
            if (s.status == SaveStatus.PENDING) _state.update { it.copy(status = SaveStatus.IDLE) }
            return
        }
        _state.update { it.copy(status = SaveStatus.PENDING) }
        debounce = scope.launch {
            delay(delayMs)
            // A separate job: a new keystroke cancels the timer, never a running request.
            scope.launch { flush() }
        }
    }

    private suspend fun saveOnce(): Boolean {
        val s = _state.value
        if (!s.dirty) return true
        if (s.conflict != null || !adapter.canSave(s.draft)) return false
        val sent = s.draft
        _state.update { it.copy(status = SaveStatus.SAVING) }
        val result = adapter.send(sent, s.baseVersion)
        if (result is ApiResult.Success) {
            markSaved(sent, sent, adapter.version(result.value))
            return true
        }
        val error = (result as ApiResult.Failure).error
        val current = adapter.conflictCurrent(error)
        if (current == null) {
            _state.update { it.copy(status = SaveStatus.ERROR, error = error) }
            return false
        }
        val theirs = adapter.toFields(current)
        val merge = mergeChanges(codec, s.base, sent, theirs)
        if (merge.conflicts.isNotEmpty()) {
            val conflict = Conflict(theirs, adapter.version(current), adapter.updatedBy(current))
            _state.update { it.copy(status = SaveStatus.IDLE, conflict = conflict) }
            return false
        }
        return when (val retry = adapter.send(merge.merged, adapter.version(current))) {
            is ApiResult.Success -> {
                markSaved(sent, merge.merged, adapter.version(retry.value))
                true
            }
            is ApiResult.Failure -> {
                _state.update { it.copy(status = SaveStatus.ERROR, error = retry.error) }
                false
            }
        }
    }

    private fun markSaved(sent: F, stored: F, version: Long) {
        _state.update { s ->
            s.copy(base = stored, baseVersion = version, draft = rebase(codec, s.draft, sent, stored), status = SaveStatus.SAVED, error = null)
        }
    }
}
