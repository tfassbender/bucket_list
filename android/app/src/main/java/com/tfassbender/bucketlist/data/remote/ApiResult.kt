package com.tfassbender.bucketlist.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.Response
import java.io.IOException

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

/** Everything that can go wrong with an API call (the web app's ApiError, frontend/src/api/client.ts). */
sealed interface ApiError {

    /** The stable code the UI translates (`error_<CODE>`, doc/api.md "Conventions"). */
    val code: String

    /** The server answered with an error status; [body] is kept for 409 bodies (`current`). */
    data class Server(val status: Int, override val code: String, val body: String?) : ApiError

    /** No connection or a timeout. */
    data class Network(val cause: IOException) : ApiError {
        override val code get() = NETWORK_ERROR
    }

    /** 2xx, but the body didn't match the DTOs, or something unexpected happened on this side. */
    data class Unexpected(val cause: Exception) : ApiError {
        override val code get() = UNKNOWN
    }

    companion object {
        const val NETWORK_ERROR = "NETWORK_ERROR"
        const val UNKNOWN = "UNKNOWN"
        const val VERSION_CONFLICT = "VERSION_CONFLICT"
    }
}

val ApiError.status: Int? get() = (this as? ApiError.Server)?.status

fun ApiError.isStatus(status: Int): Boolean = this.status == status

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) action(value)
    return this
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.value

fun ApiResult<*>.errorOrNull(): ApiError? = (this as? ApiResult.Failure)?.error

/** Executes a Retrofit call and maps every outcome to an [ApiResult]. */
suspend fun <T : Any> apiCall(call: suspend () -> Response<T>): ApiResult<T> {
    val response = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        return ApiResult.Failure(ApiError.Network(e))
    } catch (e: SerializationException) {
        return ApiResult.Failure(ApiError.Unexpected(e))
    } catch (e: IllegalArgumentException) { // also thrown by the kotlinx converter for bad JSON
        return ApiResult.Failure(ApiError.Unexpected(e))
    }
    val body = response.body()
    if (response.isSuccessful && body != null) return ApiResult.Success(body)
    if (response.isSuccessful) return ApiResult.Failure(ApiError.Unexpected(IllegalStateException("empty response body")))
    val errorBody = try {
        response.errorBody()?.string()
    } catch (_: IOException) {
        null
    }
    return ApiResult.Failure(parseError(response.code(), errorBody))
}

/** For endpoints that answer `204 No Content`. */
suspend fun apiCallNoContent(call: suspend () -> Response<Unit>): ApiResult<Unit> = apiCall {
    val response = call()
    if (response.isSuccessful && response.body() == null) Response.success(Unit, response.raw()) else response
}

/** The error body is `{"code": "...", "message": "..."}`; anything else (a proxy page) gives a generic code. */
fun parseError(status: Int, body: String?): ApiError.Server {
    val code = errorCode(body) ?: if (status == 401) "UNAUTHORIZED" else if (status >= 500) "INTERNAL_ERROR" else ApiError.UNKNOWN
    return ApiError.Server(status, code, body)
}

internal fun errorCode(body: String?): String? = try {
    body?.takeIf { it.isNotBlank() }?.let { JsonConfig.json.parseToJsonElement(it).jsonObject["code"]?.jsonPrimitive?.contentOrNull }
} catch (_: IllegalArgumentException) { // also covers SerializationException
    null
}

/** The `current` entity of a 409 VERSION_CONFLICT body, or null if this isn't one. */
fun <T> ApiError.conflictCurrent(deserializer: DeserializationStrategy<T>): T? {
    if (this !is ApiError.Server || status != 409 || code != ApiError.VERSION_CONFLICT || body == null) return null
    return try {
        val current = JsonConfig.json.parseToJsonElement(body).jsonObject["current"] ?: return null
        JsonConfig.json.decodeFromJsonElement(deserializer, current)
    } catch (_: IllegalArgumentException) {
        null
    }
}
