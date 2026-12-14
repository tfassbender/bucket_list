package com.tfassbender.bucketlist.data.repo

import com.tfassbender.bucketlist.data.local.SessionStore
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.AuthConfig
import com.tfassbender.bucketlist.data.remote.AuthResponse
import com.tfassbender.bucketlist.data.remote.BucketListApi
import com.tfassbender.bucketlist.data.remote.ChangePasswordRequest
import com.tfassbender.bucketlist.data.remote.DisplayNameRequest
import com.tfassbender.bucketlist.data.remote.EmailRequest
import com.tfassbender.bucketlist.data.remote.LanguageRequest
import com.tfassbender.bucketlist.data.remote.LoginRequest
import com.tfassbender.bucketlist.data.remote.Me
import com.tfassbender.bucketlist.data.remote.RegisterRequest
import com.tfassbender.bucketlist.data.remote.ThemeRequest
import com.tfassbender.bucketlist.data.remote.TokenProvider
import com.tfassbender.bucketlist.data.remote.UnauthorizedListener
import com.tfassbender.bucketlist.data.remote.apiCall
import com.tfassbender.bucketlist.data.remote.apiCallNoContent
import com.tfassbender.bucketlist.data.remote.onSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Whether someone is logged in on this device. */
sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val token: String) : SessionState
}

/**
 * The session (frontend/src/auth/AuthContext.tsx): the token, kept encrypted in [SessionStore], and the
 * account ([me]). [signIn] stores the session of a successful login/register/change-password/logout-all
 * response; a revoked or expired token ([onUnauthorized]) logs out.
 */
class AuthRepository(
    private val api: () -> BucketListApi,
    private val sessionStore: SessionStore,
    private val scope: CoroutineScope,
    private val onSignedOut: () -> Unit,
) : TokenProvider, UnauthorizedListener {

    private val _session = MutableStateFlow<SessionState>(SessionState.Loading)
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _me = MutableStateFlow<Me?>(null)
    val me: StateFlow<Me?> = _me.asStateFlow()

    @Volatile
    private var currentToken: String? = null

    override fun token(): String? = currentToken

    suspend fun load() {
        val token = sessionStore.token()
        currentToken = token
        _session.value = if (token != null) SessionState.LoggedIn(token) else SessionState.LoggedOut
    }

    /** Called on OkHttp's thread when the server rejects the token. */
    override fun onUnauthorized() {
        scope.launch { signOut() }
    }

    suspend fun signIn(response: AuthResponse) {
        val token = response.token ?: return
        sessionStore.save(token)
        currentToken = token
        _me.value = response.toMe()
        _session.value = SessionState.LoggedIn(token)
    }

    /** Forgets the session on this device only (doc/accounts_and_sharing.md: a normal logout). */
    suspend fun signOut() {
        if (_session.value == SessionState.LoggedOut) return
        currentToken = null
        sessionStore.clear()
        _me.value = null
        _session.value = SessionState.LoggedOut
        onSignedOut()
    }

    suspend fun config(): ApiResult<AuthConfig> = apiCall { api().config() }

    suspend fun refreshMe(): ApiResult<Me> = apiCall { api().me() }.onSuccess { _me.value = it }

    suspend fun login(email: String, password: String): ApiResult<AuthResponse> =
        apiCall { api().login(LoginRequest(email, password)) }.onSuccess { signIn(it) }

    /** With email verification on, the response has no token: the user confirms the email first. */
    suspend fun register(email: String, displayName: String, password: String, language: String): ApiResult<AuthResponse> =
        apiCall { api().register(RegisterRequest(email, displayName, password, language)) }.onSuccess { signIn(it) }

    suspend fun resendVerification(email: String): ApiResult<Unit> = apiCallNoContent { api().resendVerification(EmailRequest(email)) }

    suspend fun forgotPassword(email: String): ApiResult<Unit> = apiCallNoContent { api().forgotPassword(EmailRequest(email)) }

    /** Revokes all other sessions; this device continues with the returned token. */
    suspend fun changePassword(current: String, new: String): ApiResult<AuthResponse> =
        apiCall { api().changePassword(ChangePasswordRequest(current, new)) }.onSuccess { signIn(it) }

    suspend fun logoutAll(): ApiResult<AuthResponse> = apiCall { api().logoutAll() }.onSuccess { signIn(it) }

    suspend fun updateLanguage(language: String): ApiResult<Me> =
        apiCall { api().updateLanguage(LanguageRequest(language)) }.onSuccess { _me.value = it }

    suspend fun updateTheme(theme: String): ApiResult<Me> =
        apiCall { api().updateTheme(ThemeRequest(theme)) }.onSuccess { _me.value = it }

    suspend fun updateDisplayName(displayName: String): ApiResult<Me> =
        apiCall { api().updateDisplayName(DisplayNameRequest(displayName)) }.onSuccess { _me.value = it }
}
