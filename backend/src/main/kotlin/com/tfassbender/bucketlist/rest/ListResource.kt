package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.auth.AuthService
import com.tfassbender.bucketlist.image.ImageUrlSigner
import com.tfassbender.bucketlist.space.SpaceService
import com.tfassbender.bucketlist.space.model.BucketList
import com.tfassbender.bucketlist.space.model.ImageId
import com.tfassbender.bucketlist.space.model.ItemId
import com.tfassbender.bucketlist.space.model.ListId
import com.tfassbender.bucketlist.space.model.Space
import com.tfassbender.bucketlist.space.model.SpaceId
import jakarta.annotation.security.RolesAllowed
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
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
import org.jboss.resteasy.reactive.RestForm
import org.jboss.resteasy.reactive.multipart.FileUpload
import java.nio.file.Files

/** Lists and their items inside a space. */
@Path("/api/spaces/{spaceId}/lists")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("user")
class ListResource(
    private val spaces: SpaceService,
    private val auth: AuthService,
    private val imageUrls: ImageUrlSigner,
) {

    @PathParam("spaceId")
    lateinit var spaceId: String

    @Context
    lateinit var sc: SecurityContext

    private val me get() = currentUserId(sc)
    private val space get() = SpaceId(spaceId)

    @POST
    fun createList(request: ListRequestDto): Response {
        val (space, list) = spaces.createList(me, space, request.toFields())
        return Response.status(Response.Status.CREATED).entity(detail(space, list)).build()
    }

    @GET
    @Path("/{listId}")
    fun getList(@PathParam("listId") listId: String): ListDetailDto =
        spaces.getList(me, space, ListId(listId)).let { (space, list) -> detail(space, list) }

    @PATCH
    @Path("/{listId}")
    fun updateList(@PathParam("listId") listId: String, request: ListRequestDto): ListDetailDto {
        val baseVersion = requireNotNull(request.baseVersion) { "baseVersion is required" }
        return spaces.updateList(me, space, ListId(listId), baseVersion, request.toFields())
            .let { (space, list) -> detail(space, list) }
    }

    @DELETE
    @Path("/{listId}")
    fun deleteList(@PathParam("listId") listId: String): Response {
        spaces.deleteList(me, space, ListId(listId))
        return Response.noContent().build()
    }

    @POST
    @Path("/{listId}/move")
    fun moveList(@PathParam("listId") listId: String, request: MoveListRequestDto): ListDetailDto =
        spaces.moveList(me, space, ListId(listId), SpaceId(request.targetSpaceId)).let { (space, list) -> detail(space, list) }

    /** Position within the space; not to be confused with [moveList], which moves to another space. */
    @POST
    @Path("/{listId}/reorder")
    fun reorderList(@PathParam("listId") listId: String, request: ReorderListRequestDto?): Response {
        spaces.reorderList(me, space, ListId(listId), request?.afterListId?.let(::ListId))
        return Response.noContent().build()
    }

    @POST
    @Path("/{listId}/items")
    fun addItem(@PathParam("listId") listId: String, request: ItemRequestDto): Response {
        val item = spaces.addItem(me, space, ListId(listId), request.toFields())
        return Response.status(Response.Status.CREATED).entity(item.toDto(imageUrls)).build()
    }

    @GET
    @Path("/{listId}/items/{itemId}")
    fun getItem(@PathParam("listId") listId: String, @PathParam("itemId") itemId: String): ItemDetailDto {
        val (space, list, item) = spaces.getItem(me, space, ListId(listId), ItemId(itemId))
        val people = auth.displayNames(listOfNotNull(item.createdBy, item.updatedBy, item.doneBy)).toPeople()
        return ItemDetailDto(space.id.value, space.name, list.id.value, list.title, list.icon, list.color, item.toDto(imageUrls), people)
    }

    @PATCH
    @Path("/{listId}/items/{itemId}")
    fun updateItem(@PathParam("listId") listId: String, @PathParam("itemId") itemId: String, request: ItemRequestDto): ItemDto {
        val baseVersion = requireNotNull(request.baseVersion) { "baseVersion is required" }
        return spaces.updateItem(me, space, ListId(listId), ItemId(itemId), baseVersion, request.toFields()).toDto(imageUrls)
    }

    @POST
    @Path("/{listId}/items/{itemId}/done")
    fun setDone(@PathParam("listId") listId: String, @PathParam("itemId") itemId: String, request: DoneRequestDto): ItemDto =
        spaces.setItemDone(me, space, ListId(listId), ItemId(itemId), request.done).toDto(imageUrls)

    @POST
    @Path("/{listId}/items/{itemId}/move")
    fun moveItem(@PathParam("listId") listId: String, @PathParam("itemId") itemId: String, request: MoveItemRequestDto?): Response {
        spaces.moveItem(me, space, ListId(listId), ItemId(itemId), request?.afterItemId?.let(::ItemId))
        return Response.noContent().build()
    }

    @DELETE
    @Path("/{listId}/items/{itemId}")
    fun deleteItem(@PathParam("listId") listId: String, @PathParam("itemId") itemId: String): Response {
        spaces.deleteItem(me, space, ListId(listId), ItemId(itemId))
        return Response.noContent().build()
    }

    /** Both variants are produced by the client (doc/design.md, "Images"); the server only validates them. */
    @POST
    @Path("/{listId}/items/{itemId}/images")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    fun addImage(
        @PathParam("listId") listId: String,
        @PathParam("itemId") itemId: String,
        @RestForm("image") image: FileUpload?,
        @RestForm("thumbnail") thumbnail: FileUpload?,
    ): Response {
        val item = spaces.addImage(me, space, ListId(listId), ItemId(itemId), image.bytes("image"), thumbnail.bytes("thumbnail"))
        return Response.status(Response.Status.CREATED).entity(item.toDto(imageUrls)).build()
    }

    @DELETE
    @Path("/{listId}/items/{itemId}/images/{imageId}")
    fun removeImage(
        @PathParam("listId") listId: String,
        @PathParam("itemId") itemId: String,
        @PathParam("imageId") imageId: String,
    ): ItemDto = spaces.removeImage(me, space, ListId(listId), ItemId(itemId), ImageId(imageId)).toDto(imageUrls)

    private fun FileUpload?.bytes(part: String): ByteArray {
        requireNotNull(this) { "The multipart part '$part' is missing" }
        return Files.readAllBytes(uploadedFile())
    }

    private fun detail(space: Space, list: BucketList): ListDetailDto {
        val people = auth.displayNames(
            listOf(list.createdBy, list.updatedBy) + list.items.flatMap { listOfNotNull(it.createdBy, it.updatedBy, it.doneBy) },
        )
        return ListDetailDto(space.id.value, space.name, space.personal, list.toDto(imageUrls), people.toPeople())
    }
}
