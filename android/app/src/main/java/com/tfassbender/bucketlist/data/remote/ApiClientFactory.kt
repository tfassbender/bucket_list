package com.tfassbender.bucketlist.data.remote

import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object JsonConfig {
    /** Unknown fields are ignored (the server may add some); nulls are sent, so PATCH can clear a field. */
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}

/** Supplies the current session token; called on OkHttp's worker thread for every request. */
fun interface TokenProvider {
    fun token(): String?
}

/** Told when the server rejected the session (a 401 on a request that carried the token). */
fun interface UnauthorizedListener {
    fun onUnauthorized()
}

/** Thrown instead of sending the token somewhere unsafe; reported like a network error. */
class InsecureTokenTransportException(url: String) : IOException("Refusing to send the session token to $url")

/** Hosts that may be reached over plain HTTP: this machine and the emulator's view of it (debug builds). */
val PLAIN_HTTP_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

/**
 * A 401 that means "wrong input" rather than "session gone", e.g. a wrong current password
 * (frontend/src/api/client.ts, CREDENTIAL_ERROR_CODES).
 */
val CREDENTIAL_ERROR_CODES = setOf("INVALID_CREDENTIALS", "MISSING_CREDENTIALS", "EMAIL_NOT_VERIFIED")

/**
 * Adds `Authorization: Bearer <token>` to requests to the API host, and only over HTTPS or to a local dev
 * host. A 401 on such a request (except for the credential errors above) means the token is expired or
 * revoked: [unauthorizedListener] drops it and the app shows the login page (doc/api.md, "Conventions").
 */
class AuthInterceptor(
    private val apiHost: String,
    private val tokenProvider: TokenProvider,
    private val unauthorizedListener: UnauthorizedListener,
    private val plainHttpHosts: Set<String> = PLAIN_HTTP_HOSTS,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        val token = tokenProvider.token()?.takeIf { it.isNotBlank() && url.host == apiHost }
            ?: return chain.proceed(chain.request())
        if (!url.isHttps && url.host !in plainHttpHosts) {
            throw InsecureTokenTransportException(url.newBuilder().query(null).build().toString())
        }
        val response = chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer $token").build())
        if (response.code == 401) {
            val code = errorCode(response.peekBody(16_384).string())
            if (code !in CREDENTIAL_ERROR_CODES) unauthorizedListener.onUnauthorized()
        }
        return response
    }
}

object ApiClientFactory {

    fun okHttp(
        baseUrl: HttpUrl,
        tokenProvider: TokenProvider,
        unauthorizedListener: UnauthorizedListener,
        logRequests: Boolean,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS) // image uploads
        .addInterceptor(AuthInterceptor(baseUrl.host, tokenProvider, unauthorizedListener))
        // The API never redirects; following one would bypass the token checks above.
        .followRedirects(false)
        .followSslRedirects(false)
        .apply {
            if (logRequests) {
                // BASIC = method, URL, status, duration. Never log headers: they contain the token.
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    fun api(baseUrl: String, client: OkHttpClient): BucketListApi = Retrofit.Builder()
        .baseUrl(baseUrl.toHttpUrl())
        .client(client)
        .addConverterFactory(JsonConfig.json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(BucketListApi::class.java)
}
