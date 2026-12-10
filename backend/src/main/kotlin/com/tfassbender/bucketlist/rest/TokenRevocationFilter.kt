package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.auth.AuthService
import com.tfassbender.bucketlist.auth.model.UserId
import jakarta.annotation.Priority
import jakarta.ws.rs.Priorities
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.container.ContainerRequestFilter
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.ext.Provider
import org.eclipse.microprofile.jwt.JsonWebToken

/**
 * Rejects valid-but-revoked JWTs: tokens live for a year, so "log out on all devices" and password
 * changes set the user's `tokensValidAfter`, and older tokens get a 401 here. Also rejects tokens of
 * deleted accounts. Requests without a token pass through (public endpoints; `@RolesAllowed` guards the rest).
 */
@Provider
@Priority(Priorities.AUTHORIZATION)
class TokenRevocationFilter(private val auth: AuthService) : ContainerRequestFilter {

    override fun filter(requestContext: ContainerRequestContext) {
        val jwt = requestContext.securityContext.userPrincipal as? JsonWebToken ?: return
        if (!auth.acceptsToken(UserId(jwt.name), jwt.issuedAtTime)) {
            requestContext.abortWith(
                Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ErrorResponse(code = "TOKEN_REVOKED", message = "The session was ended, please log in again"))
                    .build(),
            )
        }
    }
}
