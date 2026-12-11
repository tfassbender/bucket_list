package com.tfassbender.bucketlist.rest

import com.fasterxml.jackson.annotation.JsonInclude
import com.tfassbender.bucketlist.auth.AuthError
import com.tfassbender.bucketlist.auth.AuthException
import com.tfassbender.bucketlist.image.ImageUrlSigner
import com.tfassbender.bucketlist.image.model.ImageException
import com.tfassbender.bucketlist.space.model.BucketList
import com.tfassbender.bucketlist.space.model.Item
import com.tfassbender.bucketlist.space.model.SpaceError
import com.tfassbender.bucketlist.space.model.SpaceException
import com.tfassbender.bucketlist.space.model.VersionConflictException
import jakarta.inject.Inject
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jboss.logging.Logger
import java.util.UUID

/**
 * The single place where exceptions become JSON. The [ErrorResponse.code] is the stable contract the
 * clients translate; framework exceptions (404, the 401 for a missing bearer, …) keep their own response.
 * Anything unexpected becomes a 500 whose details are only logged (and returned in dev).
 */
@Provider
class RestExceptionMapper @Inject constructor(
    @param:ConfigProperty(name = "bucketlist.errors.include-stack-trace", defaultValue = "false")
    private val includeStackTrace: Boolean,
    private val imageUrls: ImageUrlSigner,
) : ExceptionMapper<Throwable> {

    private val log = Logger.getLogger(RestExceptionMapper::class.java)

    override fun toResponse(exception: Throwable): Response = when (exception) {
        is AuthException -> error(statusFor(exception.error), exception.error.name, exception.message)
        is SpaceException -> error(statusFor(exception.error), exception.error.name, exception.message)
        is ImageException -> error(Response.Status.BAD_REQUEST, exception.error.name, exception.message)
        is VersionConflictException -> conflict(exception)
        is IllegalArgumentException -> error(Response.Status.BAD_REQUEST, "INVALID_REQUEST", exception.message)
        is WebApplicationException -> exception.response
        else -> internalError(exception)
    }

    private fun internalError(exception: Throwable): Response {
        val errorId = UUID.randomUUID().toString()
        log.errorf(exception, "Unhandled error (id %s)", errorId)
        val body = ErrorResponse(
            code = "INTERNAL_ERROR",
            message = if (includeStackTrace) exception.toString() else "Internal error (id $errorId)",
            errorId = errorId,
            stackTrace = if (includeStackTrace) exception.stackTraceToString() else null,
        )
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR).entity(body).build()
    }

    private fun statusFor(error: AuthError): Response.Status = when (error) {
        AuthError.INVALID_EMAIL,
        AuthError.INVALID_LANGUAGE,
        AuthError.INVALID_THEME,
        AuthError.INVALID_DISPLAY_NAME,
        AuthError.PASSWORD_TOO_SHORT,
        AuthError.PASSWORD_TOO_LONG,
        AuthError.INVALID_RESET_TOKEN,
        AuthError.INVALID_VERIFICATION_TOKEN,
        -> Response.Status.BAD_REQUEST

        AuthError.MISSING_CREDENTIALS,
        AuthError.INVALID_CREDENTIALS,
        AuthError.EMAIL_NOT_VERIFIED,
        -> Response.Status.UNAUTHORIZED

        AuthError.EMAIL_TAKEN,
        AuthError.DISPLAY_NAME_TAKEN,
        -> Response.Status.CONFLICT

        AuthError.USER_NOT_FOUND -> Response.Status.NOT_FOUND

        AuthError.EMAIL_FEATURES_DISABLED -> Response.Status.SERVICE_UNAVAILABLE
    }

    private fun statusFor(error: SpaceError): Response.Status = when (error) {
        SpaceError.SPACE_NOT_FOUND,
        SpaceError.LIST_NOT_FOUND,
        SpaceError.ITEM_NOT_FOUND,
        SpaceError.INVITE_NOT_FOUND,
        -> Response.Status.NOT_FOUND

        SpaceError.ALREADY_MEMBER -> Response.Status.CONFLICT

        SpaceError.PERSONAL_SPACE,
        SpaceError.NEW_OWNER_REQUIRED,
        SpaceError.INVALID_NEW_OWNER,
        SpaceError.INVALID_SPACE_NAME,
        SpaceError.INVALID_TITLE,
        SpaceError.INVALID_DESCRIPTION,
        SpaceError.INVALID_ICON,
        SpaceError.INVALID_COLOR,
        SpaceError.INVALID_NOTES,
        SpaceError.INVALID_TAGS,
        SpaceError.INVALID_LINK,
        SpaceError.INVALID_LOCATION,
        SpaceError.TOO_MANY_IMAGES,
        -> Response.Status.BAD_REQUEST
    }

    private fun conflict(exception: VersionConflictException): Response {
        val current: Any = when (val stored = exception.current) {
            is BucketList -> stored.toDto(imageUrls)
            is Item -> stored.toDto(imageUrls)
            else -> error("Unexpected conflict payload ${stored::class}")
        }
        return Response.status(Response.Status.CONFLICT)
            .entity(ConflictResponse("VERSION_CONFLICT", exception.message.orEmpty(), current))
            .build()
    }

    private fun error(status: Response.Status, code: String, message: String?): Response =
        Response.status(status)
            .entity(ErrorResponse(code = code, message = message ?: status.reasonPhrase))
            .build()
}

/**
 * Error JSON for the clients. [code] is translated in the UI, [message] is for logs/dev,
 * [errorId] and [stackTrace] are only set for `INTERNAL_ERROR`.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class ErrorResponse(
    val code: String,
    val message: String,
    val errorId: String? = null,
    val stackTrace: String? = null,
)

/** A 409 for an outdated `baseVersion`, carrying the stored list or item so the client can merge. */
data class ConflictResponse(val code: String, val message: String, val current: Any)
