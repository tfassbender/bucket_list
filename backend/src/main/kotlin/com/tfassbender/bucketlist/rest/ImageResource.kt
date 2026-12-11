package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.image.ImageStore
import com.tfassbender.bucketlist.image.ImageUrlSigner
import com.tfassbender.bucketlist.image.model.ImageSize
import jakarta.annotation.security.PermitAll
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.Response

/**
 * Serves image files for signed URLs. There is no bearer token (the browser loads them with `<img src>`),
 * so the signature is the access check. Every failure is a plain 404, which reveals nothing.
 */
@Path("/api/images")
@PermitAll
class ImageResource(
    private val store: ImageStore,
    private val signer: ImageUrlSigner,
) {

    @GET
    @Path("/{imageId}")
    fun image(
        @PathParam("imageId") imageId: String,
        @QueryParam("size") sizeName: String?,
        @QueryParam("exp") expiresAt: Long?,
        @QueryParam("sig") signature: String?,
    ): Response {
        val size = ImageSize.fromUrlName(sizeName) ?: return notFound()
        if (expiresAt == null || signature == null || !signer.isValid(imageId, size, expiresAt, signature)) return notFound()
        val file = store.find(imageId, size) ?: return notFound()
        return Response.ok(file.toFile(), "image/jpeg")
            // The URL is unique per image and expiry, so the browser may cache it for the rest of its lifetime.
            .header("Cache-Control", "private, max-age=${signer.secondsUntil(expiresAt)}, immutable")
            .header("X-Content-Type-Options", "nosniff")
            .build()
    }

    private fun notFound(): Response = Response.status(Response.Status.NOT_FOUND).build()
}
