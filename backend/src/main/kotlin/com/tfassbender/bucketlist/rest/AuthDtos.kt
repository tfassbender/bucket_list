package com.tfassbender.bucketlist.rest

import com.tfassbender.bucketlist.auth.AuthOutcome
import com.tfassbender.bucketlist.auth.model.User

// Request fields default to "" so a missing value reaches the service validation as a clean rejection
// instead of a deserialization error.

data class RegisterRequestDto(
    val email: String = "",
    val displayName: String = "",
    val password: String = "",
    val language: String? = null,
)

data class LoginRequestDto(val email: String = "", val password: String = "")

data class TokenRequestDto(val token: String = "")

data class EmailRequestDto(val email: String = "")

data class ResetPasswordRequestDto(val token: String = "", val newPassword: String = "")

data class ChangePasswordRequestDto(val currentPassword: String = "", val newPassword: String = "")

data class UpdateLanguageRequestDto(val language: String = "")

data class UpdateThemeRequestDto(val theme: String = "")

data class UpdateDisplayNameRequestDto(val displayName: String = "")

/** Result of register/login/verify/reset/change/logout-all. [token] is `null` only while email verification is pending. */
data class AuthResponse(
    val userId: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
    val language: String,
    val theme: String,
    val token: String?,
)

data class MeResponse(
    val userId: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
    val language: String,
    val theme: String,
)

/** Public flags the SPA reads on start, e.g. to hide the email-only flows in dev. */
data class AuthConfigResponse(val emailDisabled: Boolean)

fun User.toMeResponse(): MeResponse = MeResponse(id.value, email, displayName, emailVerified, language, theme)

fun AuthOutcome.toResponse(): AuthResponse =
    AuthResponse(user.id.value, user.email, user.displayName, user.emailVerified, user.language, user.theme, token)
