package com.tfassbender.bucketlist.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.errorOrNull
import com.tfassbender.bucketlist.domain.Languages
import com.tfassbender.bucketlist.domain.Theme
import com.tfassbender.bucketlist.ui.applyLanguage
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.AppInput
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.CircleIconButton
import com.tfassbender.bucketlist.ui.common.ConfirmDialog
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FieldLabel
import com.tfassbender.bucketlist.ui.common.FormActions
import com.tfassbender.bucketlist.ui.common.LabeledField
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.MutedText
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.Panel
import com.tfassbender.bucketlist.ui.common.SelectField
import com.tfassbender.bucketlist.ui.common.TopBar
import com.tfassbender.bucketlist.ui.common.currentLocale
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

/** Display name, language, theme, password, logout (AccountPage.tsx). */
@Composable
fun AccountScreen() {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val me by container.auth.me.collectAsState()
    val account = me ?: return
    Page {
        TopBar { CircleIconButton(R.drawable.fa_arrow_left, stringResource(R.string.common_back), { navigator.back() }) }
        Text(stringResource(R.string.account_title), fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = AppTheme.colors.text)
        Text(account.email, Modifier.padding(top = Dimens.space1), color = AppTheme.colors.textMuted)
        DisplayNameSection(account.displayName)
        LanguageSection()
        ThemeSection(Theme.fromValue(account.theme))
        ChangePasswordSection()
        LogoutSection()
    }
}

@Composable
private fun DisplayNameSection(displayName: String) {
    val auth = LocalContainer.current.auth
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(displayName) { mutableStateOf(displayName) }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    Column(Modifier.padding(top = Dimens.space5), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(stringResource(R.string.auth_displayName))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
            AppInput(name, { name = it; saved = false }, Modifier.weight(1f), maxLength = 15)
            AppButton(stringResource(R.string.common_save), kind = ButtonKind.PRIMARY, enabled = name != displayName, onClick = {
                error = null
                scope.launch {
                    when (val result = auth.updateDisplayName(name)) {
                        is ApiResult.Success -> saved = true
                        is ApiResult.Failure -> error = result.error
                    }
                }
            })
        }
        MutedText(stringResource(if (saved) R.string.common_saved else R.string.auth_displayNameHint))
        ErrorMessage(error)
    }
}

/** Applied at once and saved to the account, so it follows the user to other devices. */
@Composable
private fun LanguageSection() {
    val auth = LocalContainer.current.auth
    val scope = rememberCoroutineScope()
    val current = Languages.toSupported(currentLocale().language) ?: Languages.DEFAULT
    var error by remember { mutableStateOf<ApiError?>(null) }
    Column(Modifier.padding(top = Dimens.space5)) {
        SelectField(
            label = stringResource(R.string.account_language),
            options = Languages.SUPPORTED,
            selected = current,
            optionLabel = { stringResource(if (it == "en") R.string.account_languages_en else R.string.account_languages_de) },
            onSelect = { language ->
                error = null
                // Saved first: switching the locale recreates the screen and would cancel the request.
                scope.launch {
                    error = auth.updateLanguage(language).errorOrNull()
                    if (error == null) applyLanguage(language)
                }
            },
        )
        ErrorMessage(error)
    }
}

/** Like the language: applied at once and saved to the account (ProfileSections.tsx). */
@Composable
private fun ThemeSection(accountTheme: Theme?) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val deviceTheme by container.preferences.theme.collectAsState(initial = Theme.SYSTEM)
    var error by remember { mutableStateOf<ApiError?>(null) }
    Column(Modifier.padding(top = Dimens.space5)) {
        SelectField(
            label = stringResource(R.string.account_theme),
            options = Theme.entries,
            selected = accountTheme ?: deviceTheme,
            optionLabel = {
                stringResource(
                    when (it) {
                        Theme.SYSTEM -> R.string.account_themes_system
                        Theme.DARK -> R.string.account_themes_dark
                        Theme.LIGHT -> R.string.account_themes_light
                    },
                )
            },
            onSelect = { theme ->
                error = null
                scope.launch {
                    container.preferences.setTheme(theme)
                    error = container.auth.updateTheme(theme.value).errorOrNull()
                }
            },
        )
        ErrorMessage(error)
    }
}

/** A password change revokes all other sessions; this device continues with the returned token. */
@Composable
private fun ChangePasswordSection() {
    val auth = LocalContainer.current.auth
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    Panel(Modifier.padding(top = Dimens.space5)) {
        FieldLabel(stringResource(R.string.account_changePassword))
        LabeledField(stringResource(R.string.account_currentPassword), current, { current = it }, password = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
            LabeledField(stringResource(R.string.auth_newPassword), next, { next = it }, password = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            MutedText(stringResource(R.string.auth_passwordHint))
        }
        if (done) MutedText(stringResource(R.string.account_passwordChanged))
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.account_changePassword), kind = ButtonKind.PRIMARY, onClick = {
                error = null
                scope.launch {
                    when (val result = auth.changePassword(current, next)) {
                        is ApiResult.Success -> {
                            current = ""
                            next = ""
                            done = true
                        }
                        is ApiResult.Failure -> error = result.error
                    }
                }
            })
        }
    }
}

/** "Log out" only forgets the token here; "on all devices" revokes every older token on the server. */
@Composable
private fun LogoutSection() {
    val auth = LocalContainer.current.auth
    val scope = rememberCoroutineScope()
    var confirmAll by remember { mutableStateOf(false) }
    var loggedOutOthers by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = Dimens.space5), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        AppButton(stringResource(R.string.account_logout), { scope.launch { auth.signOut() } }, Modifier.fillMaxWidth(), icon = R.drawable.fa_right_from_bracket)
        AppButton(stringResource(R.string.account_logoutAll), { confirmAll = true }, Modifier.fillMaxWidth(), kind = ButtonKind.DANGER, icon = R.drawable.fa_shield_halved)
        if (loggedOutOthers) MutedText(stringResource(R.string.account_loggedOutOthers))
    }
    if (confirmAll) {
        ConfirmDialog(
            title = stringResource(R.string.account_logoutAll),
            message = stringResource(R.string.account_logoutAllMessage),
            confirmLabel = stringResource(R.string.account_logoutAllConfirm),
            onConfirm = { auth.logoutAll().also { if (it is ApiResult.Success) loggedOutOthers = true } },
            onClose = { confirmAll = false },
        )
    }
}
