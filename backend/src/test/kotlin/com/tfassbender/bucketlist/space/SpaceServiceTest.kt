package com.tfassbender.bucketlist.space

import com.tfassbender.bucketlist.space.model.EVA
import com.tfassbender.bucketlist.space.model.ItemFields
import com.tfassbender.bucketlist.space.model.ItemId
import com.tfassbender.bucketlist.space.model.ListFields
import com.tfassbender.bucketlist.space.model.MAX
import com.tfassbender.bucketlist.space.model.NOW
import com.tfassbender.bucketlist.space.model.Role
import com.tfassbender.bucketlist.space.model.SpaceError
import com.tfassbender.bucketlist.space.model.SpaceException
import com.tfassbender.bucketlist.space.model.SpaceId
import com.tfassbender.bucketlist.space.model.TOBIAS
import com.tfassbender.bucketlist.space.model.VersionConflictException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpaceServiceTest {

    @TempDir
    lateinit var dataDir: Path

    private var nextId = 0
    private val repository by lazy { SpaceRepository(dataDir) }
    private val service by lazy {
        SpaceService(repository, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(7)) { "id-${nextId++}" }
    }
    private val travel = ListFields("Reisen", "Orte, die wir sehen wollen", "plane", "sky")

    @Test
    fun `the personal space is created once and listed first`() {
        val shared = service.createSpace(TOBIAS, "Zusammen")

        val first = service.listSpaces(TOBIAS)
        val second = service.listSpaces(TOBIAS)

        assertTrue(first[0].personal)
        assertEquals(first[0].id, second[0].id)
        assertEquals(listOf(shared.id), first.drop(1).map { it.id })
    }

    @Test
    fun `non-members get SPACE_NOT_FOUND for every space operation`() {
        val space = service.createSpace(TOBIAS, "Privat")

        val read = assertThrows<SpaceException> { service.getSpace(EVA, space.id) }
        val write = assertThrows<SpaceException> { service.createList(EVA, space.id, travel) }

        assertEquals(SpaceError.SPACE_NOT_FOUND, read.error)
        assertEquals(SpaceError.SPACE_NOT_FOUND, write.error)
        assertFalse(service.listSpaces(EVA).any { it.id == space.id })
    }

    @Test
    fun `invite, preview and accept`() {
        val space = service.createSpace(TOBIAS, "Tobias & Eva")
        val invite = service.createInvite(TOBIAS, space.id)

        val preview = service.previewInvite(EVA, invite.rawToken)
        val joined = service.acceptInvite(EVA, invite.rawToken)

        assertEquals(space.id, preview.space.id)
        assertFalse(preview.alreadyMember)
        assertEquals(NOW.plus(Duration.ofDays(7)), invite.expiresAt)
        assertEquals(Role.MEMBER, joined.roleOf(EVA))
        assertEquals(SpaceError.INVITE_NOT_FOUND, assertThrows<SpaceException> { service.acceptInvite(MAX, invite.rawToken) }.error)
    }

    @Test
    fun `the last member leaving deletes the space file`() {
        val space = service.createSpace(TOBIAS, "Kurz")

        service.leaveSpace(TOBIAS, space.id, null)

        assertNull(SpaceRepository(dataDir).findById(space.id))
    }

    @Test
    fun `list and item lifecycle`() {
        val spaceId = service.listSpaces(TOBIAS)[0].id
        val (_, list) = service.createList(TOBIAS, spaceId, travel)
        val item = service.addItem(TOBIAS, spaceId, list.id, ItemFields("Island", targetDate = LocalDate.of(2027, 6, 1)))
        val second = service.addItem(TOBIAS, spaceId, list.id, ItemFields("Japan"))

        service.setItemDone(TOBIAS, spaceId, list.id, item.id, true)
        service.moveItem(TOBIAS, spaceId, list.id, second.id, null)
        val edited = service.updateItem(TOBIAS, spaceId, list.id, item.id, 2, ItemFields("Island im Winter"))
        val stored = service.getList(TOBIAS, spaceId, list.id).second

        assertEquals(listOf("Japan", "Island im Winter"), stored.items.map { it.title })
        assertEquals(3, edited.version)
        assertTrue(stored.items[1].done)
        assertThrows<VersionConflictException> { service.updateItem(TOBIAS, spaceId, list.id, item.id, 2, ItemFields("x")) }

        service.deleteItem(TOBIAS, spaceId, list.id, ItemId(second.id.value))
        assertEquals(1, service.getList(TOBIAS, spaceId, list.id).second.items.size)
    }

    @Test
    fun `moving a list needs membership in both spaces`() {
        val personal = service.listSpaces(TOBIAS)[0].id
        val shared = service.createSpace(TOBIAS, "Zusammen").id
        val evasSpace = service.createSpace(EVA, "Eva").id
        val (_, list) = service.createList(TOBIAS, personal, travel)

        val notMember = assertThrows<SpaceException> { service.moveList(TOBIAS, personal, list.id, evasSpace) }
        service.moveList(TOBIAS, personal, list.id, shared)

        assertEquals(SpaceError.SPACE_NOT_FOUND, notMember.error)
        assertTrue(service.getSpace(TOBIAS, personal).lists.isEmpty())
        assertEquals(listOf(list.id), service.getSpace(TOBIAS, shared).lists.map { it.id })
    }

    @Test
    fun `spaces are read back from disk`() {
        val spaceId = service.createSpace(TOBIAS, "Zusammen").id
        val (_, list) = service.createList(TOBIAS, spaceId, travel)
        service.addItem(TOBIAS, spaceId, list.id, ItemFields("Island", tags = listOf("Natur"), targetDate = LocalDate.of(2027, 6, 1)))

        val reloaded = SpaceRepository(dataDir).findById(SpaceId(spaceId.value))!!

        assertEquals(service.getSpace(TOBIAS, spaceId), reloaded)
    }
}
