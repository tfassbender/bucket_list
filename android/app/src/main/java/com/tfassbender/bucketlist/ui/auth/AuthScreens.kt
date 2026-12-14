package com.tfassbender.bucketlist.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.getOrNull
import com.tfassbender.bucketlist.domain.Languages
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.LabeledField
import com.tfassbender.bucketlist.ui.common.LinkText
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.currentLocale
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

/** Frame of the logged-out pages: brand, a card with the form, links below (AuthLayout.tsx). */
@Composable
private fun AuthLayout(title: String, links: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = AppTheme.colors
    Page {
        Column(Modifier.padding(vertical = Dimens.space4)) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = Dimens.space5),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.brand_icon), contentDescription = null, Modifier.size(Dimens.iconTileLg))
                Text(stringResource(R.string.app_name), fontSize = FontSizes.xxl, fontWeight = FontWeight.Bold, color = colors.text)
            }
            val shape = RoundedCornerShape(Dimens.radiusMd)
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.bgElevated, shape)
                    .border(Dimens.line, colors.border, shape)
                    .padding(horizontal = Dimens.space4, vertical = Dimens.space5),
                verticalArrangement = Arrangement.spacedBy(Dimens.space4),
            ) {
                Text(title, fontSize = FontSizes.lg, fontWeight = FontWeight.Bold, color = colors.text)
                content()
            }
            Column(
                Modifier.fillMaxWidth().padding(top = Dimens.space4),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.space2),
                content = links,
            )
        }
    }
}

@Composable
private fun AuthInfo(text: String) {
    Text(text, color = AppTheme.colors.textMuted)
}

@Composable
private fun LinkRow(prefix: String?, link: String, onClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1), verticalAlignment = Alignment.CenterVertically) {
        if (prefix != null) Text(prefix, color = AppTheme.colors.textMuted, fontSize = FontSizes.sm)
        LinkText(link, onClick, fontSize = FontSizes.sm)
    }
}

/** Whether the server sends emails (forgot password is only offered then); useAuthConfig.ts. */
@Composable
private fun rememberEmailEnabled(): Boolean {
    val auth = LocalContainer.current.auth
    var enabled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { enabled = auth.config().getOrNull()?.emailDisabled == false }
    return enabled
}

@Composable
fun LoginScreen() {
    val auth = LocalContainer.current.auth
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resent by remember { mutableStateOf(false) }
    val emailEnabled = rememberEmailEnabled()

    fun submit() {
        busy = true
        error = null
        scope.launch {
            val result = auth.login(email, password)
            if (result is ApiResult.Failure) {
                error = result.error
                busy = false
            }
        }
    }

    AuthLayout(
        title = stringResource(R.string.auth_login_title),
        links = {
            LinkRow(stringResource(R.string.auth_login_noAccount), stringResource(R.string.auth_register_link)) { navigator.push(Screen.Register) }
            if (emailEnabled) LinkRow(null, stringResource(R.string.auth_forgot_link)) { navigator.push(Screen.ForgotPassword) }
        },
    ) {
        LabeledField(stringResource(R.string.auth_email), email, { email = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next))
        LabeledField(stringResource(R.string.auth_password), password, { password = it }, password = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (!busy) submit() }))
        ErrorMessage(error)
        if (error?.code == "EMAIL_NOT_VERIFIED") {
            if (resent) {
                AuthInfo(stringResource(R.string.auth_verify_resent))
            } else {
                LinkText(stringResource(R.string.auth_verify_resend), { scope.launch { auth.resendVerification(email); resent = true } })
            }
        }
        AppButton(stringResource(R.string.auth_login_submit), ::submit, Modifier.fillMaxWidth(), kind = ButtonKind.PRIMARY, enabled = !busy)
    }
}

@Composable
fun RegisterScreen() {
    val auth = LocalContainer.current.auth
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    // The account starts in the language the user is looking at while registering.
    val language = Languages.toSupported(currentLocale().language) ?: Languages.DEFAULT
    var email by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingVerification by rememberSaveable { mutableStateOf(false) }

    val links: @Composable ColumnScope.() -> Unit = { LinkRow(null, stringResource(R.string.auth_login_link)) { navigator.back() } }
    if (pendingVerification) {
        AuthLayout(stringResource(R.string.auth_register_checkEmailTitle), links) {
            AuthInfo(stringResource(R.string.auth_register_checkEmail, email))
        }
        return
    }

    fun submit() {
        busy = true
        error = null
        scope.launch {
            when (val result = auth.register(email, displayName, password, language)) {
                is ApiResult.Success -> if (result.value.token == null) pendingVerification = true
                is ApiResult.Failure -> error = result.error
            }
            busy = false
        }
    }

    AuthLayout(stringResource(R.string.auth_register_title), links) {
        LabeledField(stringResource(R.string.auth_email), email, { email = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next))
        LabeledField(stringResource(R.string.auth_displayName), displayName, { displayName = it },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        AuthInfo(stringResource(R.string.auth_displayNameHint))
        LabeledField(stringResource(R.string.auth_password), password, { password = it }, password = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
        AuthInfo(stringResource(R.string.auth_passwordHint))
        ErrorMessage(error)
        AppButton(stringResource(R.string.auth_register_submit), ::submit, Modifier.fillMaxWidth(), kind = ButtonKind.PRIMARY, enabled = !busy)
    }
}

@Composable
fun ForgotPasswordScreen() {
    val auth = LocalContainer.current.auth
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }

    AuthLayout(stringResource(R.string.auth_forgot_title), links = { LinkRow(null, stringResource(R.string.auth_login_link)) { navigator.back() } }) {
        if (sent) {
            AuthInfo(stringResource(R.string.auth_forgot_sent))
        } else {
            AuthInfo(stringResource(R.string.auth_forgot_intro))
            LabeledField(stringResource(R.string.auth_email), email, { email = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done))
            ErrorMessage(error)
            AppButton(stringResource(R.string.auth_forgot_submit), {
                error = null
                scope.launch {
                    when (val result = auth.forgotPassword(email)) {
                        is ApiResult.Success -> sent = true
                        is ApiResult.Failure -> error = result.error
                    }
                }
            }, Modifier.fillMaxWidth(), kind = ButtonKind.PRIMARY)
        }
    }
}
