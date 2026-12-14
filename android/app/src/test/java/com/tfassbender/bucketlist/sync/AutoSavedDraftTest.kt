package com.tfassbender.bucketlist.sync

import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The autosave rules of doc/sync.md (the web's useAutoSavedDraft / useVersionedSave / useDraft). */
@OptIn(ExperimentalCoroutinesApi::class)
class AutoSavedDraftTest {

    data class Fields(val title: String, val notes: String)
    data class Entity(val fields: Fields, val version: Long, val updatedBy: String)

    private val codec = FieldCodec<Fields>(values = { listOf(it.title, it.notes) }, fromValues = { Fields(it[0] as String, it[1] as String) })

    /** A tiny server with optimistic locking: 409 with the current entity when the base version is old. */
    private class FakeServer(var current: Entity) : DraftAdapter<Entity, Fields> {
        val sent = mutableListOf<Pair<Fields, Long>>()
        var inFlight = 0
        var maxInFlight = 0
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun send(fields: Fields, baseVersion: Long): ApiResult<Entity> {
            inFlight++
            maxInFlight = maxOf(maxInFlight, inFlight)
            gate?.await()
            inFlight--
            sent += fields to baseVersion
            if (baseVersion != current.version) return ApiResult.Failure(ApiError.Server(409, ApiError.VERSION_CONFLICT, null))
            current = Entity(fields, current.version + 1, ME)
            return ApiResult.Success(current)
        }

        override fun toFields(entity: Entity) = entity.fields
        override fun version(entity: Entity) = entity.version
        override fun updatedBy(entity: Entity) = entity.updatedBy
        override fun conflictCurrent(error: ApiError) = if (error.code == ApiError.VERSION_CONFLICT) current else null
        override fun canSave(fields: Fields) = fields.title.isNotBlank()

        /** Someone else saves a change. */
        fun changeByOther(fields: Fields) {
            current = Entity(fields, current.version + 1, EVA)
        }
    }

    private val start = Fields("Lisbon", "")

    private fun TestScope.draft(server: FakeServer) =
        AutoSavedDraft(backgroundScope, server.current.fields, server.current.version, codec, server, delayMs = 800)

    @Test
    fun `saves 800 ms after the last change`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        draft.update { it.copy(notes = "I") }
        advanceTimeBy(500)
        draft.update { it.copy(notes = "In spring") }
        advanceTimeBy(700)
        runCurrent()
        assertEquals(0, server.sent.size)
        assertEquals(SaveStatus.PENDING, draft.state.value.status)
        advanceTimeBy(200)
        runCurrent()
        assertEquals(listOf(Fields("Lisbon", "In spring") to 1L), server.sent)
        assertEquals(SaveStatus.SAVED, draft.state.value.status)
        assertEquals(2L, draft.state.value.baseVersion)
        assertFalse(draft.state.value.dirty)
    }

    @Test
    fun `waits while the title is empty`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        draft.update { it.copy(title = " ") }
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(0, server.sent.size)
        assertFalse(draft.flush())
    }

    @Test
    fun `saves never overlap and typing during a save is kept`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        server.gate = CompletableDeferred()
        draft.update { it.copy(notes = "a") }
        val first = backgroundScope.launch { draft.flush() }
        runCurrent()
        draft.update { it.copy(notes = "ab") } // typed while the request is running
        val second = backgroundScope.launch { draft.flush() }
        runCurrent()
        server.gate!!.complete(Unit)
        first.join()
        second.join()
        assertEquals(1, server.maxInFlight)
        assertEquals(listOf(Fields("Lisbon", "a") to 1L, Fields("Lisbon", "ab") to 2L), server.sent)
        assertEquals("ab", draft.state.value.draft.notes)
        assertFalse(draft.state.value.dirty)
    }

    @Test
    fun `follows new server versions only while unchanged`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        draft.onServer(Fields("Lisbon & Porto", ""), 2)
        assertEquals("Lisbon & Porto", draft.state.value.draft.title)

        draft.update { it.copy(notes = "typing") }
        draft.onServer(Fields("Porto", ""), 3)
        assertEquals(Fields("Lisbon & Porto", "typing"), draft.state.value.draft)
        assertEquals(2L, draft.state.value.baseVersion)
    }

    @Test
    fun `merges automatically when the other change touched another field`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        server.changeByOther(Fields("Lisbon & Porto", ""))
        draft.update { it.copy(notes = "In spring") }
        assertTrue(draft.flush())
        assertEquals(Fields("Lisbon & Porto", "In spring"), server.current.fields)
        assertEquals(Fields("Lisbon & Porto", "In spring"), draft.state.value.draft)
        assertNull(draft.state.value.conflict)
    }

    @Test
    fun `asks when both changed the same field - keep mine`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        server.changeByOther(Fields("Porto", ""))
        draft.update { it.copy(title = "Lisboa") }
        assertFalse(draft.flush())
        val conflict = checkNotNull(draft.state.value.conflict)
        assertEquals(EVA, conflict.changedBy)
        assertEquals("Porto", conflict.theirs.title)

        // Autosave pauses while the dialog is open.
        draft.update { it.copy(notes = "x") }
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(1, server.sent.size) // only the first try (409); nothing while the dialog is open

        draft.keepMine()
        assertEquals(Fields("Lisboa", "x"), server.current.fields)
        assertNull(draft.state.value.conflict)
        assertFalse(draft.state.value.dirty)
    }

    @Test
    fun `asks when both changed the same field - take theirs`() = runTest {
        val server = FakeServer(Entity(start, 1, ME))
        val draft = draft(server)
        server.changeByOther(Fields("Porto", ""))
        draft.update { it.copy(title = "Lisboa") }
        draft.flush()
        draft.takeTheirs()
        assertEquals(Fields("Porto", ""), draft.state.value.draft)
        assertEquals(2L, draft.state.value.baseVersion)
        assertFalse(draft.state.value.dirty)
        assertNull(draft.state.value.conflict)
    }

    @Test
    fun `reports other errors and keeps the draft`() = runTest {
        val failing = object : DraftAdapter<Entity, Fields> by FakeServer(Entity(start, 1, ME)) {
            override suspend fun send(fields: Fields, baseVersion: Long) =
                ApiResult.Failure(ApiError.Server(400, "INVALID_LINK", null))
        }
        val draft = AutoSavedDraft(backgroundScope, start, 1, codec, failing)
        draft.update { it.copy(notes = "x") }
        assertFalse(draft.flush())
        assertEquals(SaveStatus.ERROR, draft.state.value.status)
        assertEquals("INVALID_LINK", draft.state.value.error?.code)
        assertTrue(draft.state.value.dirty)
    }

    private companion object {
        const val ME = "tobias"
        const val EVA = "eva"
    }
}
