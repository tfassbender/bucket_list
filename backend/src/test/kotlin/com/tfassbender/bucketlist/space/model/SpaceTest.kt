package com.tfassbender.bucketlist.space.model

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpaceTest {

    private val invite = Invite("hash", TOBIAS, NOW, NOW.plusSeconds(3600))
    private val shared = Space.shared(SpaceId("s"), " Tobias & Eva ", TOBIAS, NOW)
    private val withEva = shared.addInvite(invite, NOW).acceptInvite("hash", EVA, NOW)

    @Test
    fun `a shared space trims its name and makes the creator owner`() {
        assertEquals("Tobias & Eva", shared.name)
        assertEquals(Role.OWNER, shared.roleOf(TOBIAS))
    }

    @Test
    fun `accepting an invite adds a member and uses the invite up`() {
        assertEquals(Role.MEMBER, withEva.roleOf(EVA))
        assertNull(withEva.findInvite("hash", NOW))
        assertEquals(SpaceError.INVITE_NOT_FOUND, assertThrows<SpaceException> { withEva.acceptInvite("hash", MAX, NOW) }.error)
    }

    @Test
    fun `expired invites can't be accepted`() {
        val space = shared.addInvite(invite, NOW)

        val error = assertThrows<SpaceException> { space.acceptInvite("hash", EVA, NOW.plusSeconds(3601)) }

        assertEquals(SpaceError.INVITE_NOT_FOUND, error.error)
    }

    @Test
    fun `members can't accept an invite to their own space`() {
        val error = assertThrows<SpaceException> { shared.addInvite(invite, NOW).acceptInvite("hash", TOBIAS, NOW) }

        assertEquals(SpaceError.ALREADY_MEMBER, error.error)
    }

    @Test
    fun `a member can leave`() {
        val left = withEva.leave(EVA, null)!!

        assertFalse(left.isMember(EVA))
        assertTrue(left.isMember(TOBIAS))
    }

    @Test
    fun `the owner must hand over to another member before leaving`() {
        assertEquals(SpaceError.NEW_OWNER_REQUIRED, assertThrows<SpaceException> { withEva.leave(TOBIAS, null) }.error)
        assertEquals(SpaceError.INVALID_NEW_OWNER, assertThrows<SpaceException> { withEva.leave(TOBIAS, MAX) }.error)
        assertEquals(SpaceError.INVALID_NEW_OWNER, assertThrows<SpaceException> { withEva.leave(TOBIAS, TOBIAS) }.error)

        val left = withEva.leave(TOBIAS, EVA)!!

        assertEquals(Role.OWNER, left.roleOf(EVA))
        assertFalse(left.isMember(TOBIAS))
    }

    @Test
    fun `the last member leaving deletes the space`() {
        assertNull(shared.leave(TOBIAS, null))
    }

    @Test
    fun `a personal space can't be renamed, shared or left`() {
        val personal = Space.personal(SpaceId("p"), TOBIAS, NOW)

        assertEquals(SpaceError.PERSONAL_SPACE, assertThrows<SpaceException> { personal.rename("x") }.error)
        assertEquals(SpaceError.PERSONAL_SPACE, assertThrows<SpaceException> { personal.addInvite(invite, NOW) }.error)
        assertEquals(SpaceError.PERSONAL_SPACE, assertThrows<SpaceException> { personal.leave(TOBIAS, null) }.error)
    }

    @Test
    fun `space names must be 1 to 50 characters`() {
        assertEquals(SpaceError.INVALID_SPACE_NAME, assertThrows<SpaceException> { shared.rename("  ") }.error)
        assertEquals(SpaceError.INVALID_SPACE_NAME, assertThrows<SpaceException> { shared.rename("x".repeat(51)) }.error)
    }

    @Test
    fun `lists are moved after another list or to the top`() {
        val space = listOf("a", "b", "c", "d").fold(shared) { acc, id ->
            acc.addList(BucketList.create(ListId(id), ListFields(id, null, "plane", "sky"), TOBIAS, NOW))
        }
        fun Space.ids() = lists.map { it.id.value }

        assertEquals(listOf("b", "c", "a", "d"), space.moveList(ListId("a"), ListId("c")).ids())
        assertEquals(listOf("d", "a", "b", "c"), space.moveList(ListId("d"), null).ids())
        assertEquals(space, space.moveList(ListId("b"), ListId("b")))
        val missing = assertThrows<SpaceException> { space.moveList(ListId("a"), ListId("gone")) }
        assertEquals(SpaceError.LIST_NOT_FOUND, missing.error)
    }
}
