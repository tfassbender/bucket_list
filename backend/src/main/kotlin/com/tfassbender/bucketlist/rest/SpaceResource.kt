package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.auth.AuthService
import com.tfassbender.bucketlist.auth.model.UserId
import com.tfassbender.bucketlist.space.SpaceService
import com.tfassbender.bucketlist.space.model.Space
import com.tfassbender.bucketlist.space.model.SpaceId
import jakarta.annotation.security.RolesAllowed
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.GET
import jakarta.ws.rs.PATCH
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.SecurityContext

/** Spaces and invites. Lists and items are in [ListResource]. */
@Path("/api")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("user")
class SpaceResource(
    private val spaces: SpaceService,
    private val auth: AuthService,
) {

    @GET
    @Path("/spaces")
    fun listSpaces(@Context sc: SecurityContext): List<SpaceSummaryDto> {
        val me = currentUserId(sc)
        val mySpaces = spaces.listSpaces(me)
        val names = auth.displayNames(mySpaces.flatMap { space -> space.members.map { it.userId } })
        return mySpaces.map { it.toSummaryDto(me, names) }
    }

    @POST
    @Path("/spaces")
    fun createSpace(@Context sc: SecurityContext, request: SpaceNameRequestDto): Response {
        val me = currentUserId(sc)
        val space = spaces.createSpace(me, request.name)
        return Response.status(Response.Status.CREATED).entity(detail(space, me)).build()
    }

    @GET
    @Path("/spaces/{spaceId}")
    fun getSpace(@Context sc: SecurityContext, @PathParam("spaceId") spaceId: String): SpaceDetailDto {
        val me = currentUserId(sc)
        return detail(spaces.getSpace(me, SpaceId(spaceId)), me)
    }

    @PATCH
    @Path("/spaces/{spaceId}")
    fun renameSpace(@Context sc: SecurityContext, @PathParam("spaceId") spaceId: String, request: SpaceNameRequestDto): SpaceDetailDto {
        val me = currentUserId(sc)
        return detail(spaces.renameSpace(me, SpaceId(spaceId), request.name), me)
    }

    @POST
    @Path("/spaces/{spaceId}/leave")
    fun leaveSpace(@Context sc: SecurityContext, @PathParam("spaceId") spaceId: String, request: LeaveSpaceRequestDto?): Response {
        spaces.leaveSpace(currentUserId(sc), SpaceId(spaceId), request?.newOwnerId?.let(::UserId))
        return Response.noContent().build()
    }

    @POST
    @Path("/spaces/{spaceId}/invites")
    fun createInvite(@Context sc: SecurityContext, @PathParam("spaceId") spaceId: String): Response {
        val invite = spaces.createInvite(currentUserId(sc), SpaceId(spaceId))
        return Response.status(Response.Status.CREATED).entity(CreatedInviteDto(invite.rawToken, invite.expiresAt)).build()
    }

    @GET
    @Path("/invites/{token}")
    fun previewInvite(@Context sc: SecurityContext, @PathParam("token") token: String): InvitePreviewDto {
        val preview = spaces.previewInvite(currentUserId(sc), token)
        val inviter = auth.displayNames(listOf(preview.invite.createdBy))[preview.invite.createdBy].orEmpty()
        return InvitePreviewDto(preview.space.id.value, preview.space.name, inviter, preview.invite.expiresAt, preview.alreadyMember)
    }

    @POST
    @Path("/invites/{token}/accept")
    fun acceptInvite(@Context sc: SecurityContext, @PathParam("token") token: String): SpaceDetailDto {
        val me = currentUserId(sc)
        return detail(spaces.acceptInvite(me, token), me)
    }

    private fun detail(space: Space, me: UserId): SpaceDetailDto =
        space.toDetailDto(me, auth.displayNames(space.referencedUsers()))
}
