package com.tfassbender.bucketlist.ui.invite

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.InvitePreview
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FaIcon
import com.tfassbender.bucketlist.ui.common.LinkText
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.Loading
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.Panel
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch
import java.net.URLDecoder

private val TOKEN = Regex("^[A-Za-z0-9_-]+$")

/**
 * The invite token from what the user pasted: a link `https://…/invite/<token>` (as the web app builds it,
 * InviteSection.tsx) or the bare token. Null if it is neither.
 */
fun inviteTokenFrom(text: String): String? {
    val trimmed = text.trim()
    val candidate = if ("/invite/" in trimmed) {
        URLDecoder.decode(trimmed.substringAfter("/invite/").substringBefore('?').substringBefore('#').trimEnd('/'), "UTF-8")
    } else {
        trimmed
    }
    return candidate.takeIf { it.matches(TOKEN) }
}

/** Shows who invites into which space, then joins it (InvitePage.tsx). */
@Composable
fun InviteScreen(screen: Screen.Invite) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<ApiResult<InvitePreview>?>(null) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    LaunchedEffect(screen.token) { preview = container.repository.previewInvite(screen.token) }

    fun openSpace(spaceId: String) {
        container.appScope.launch {
            container.preferences.setCurrentSpaceId(spaceId)
            navigator.resetTo(Screen.Home)
        }
    }

    val result = preview ?: return Loading()
    Page {
        Panel(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            FaIcon(R.drawable.fa_user_group, size = 32.dp, tint = AppTheme.colors.violet)
            when (result) {
                is ApiResult.Failure -> ErrorMessage(result.error)
                is ApiResult.Success -> {
                    val invite = result.value
                    Text(stringResource(R.string.invite_pageTitle), fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = AppTheme.colors.text)
                    Text(stringResource(R.string.invite_invitedBy, invite.invitedBy, invite.spaceName), color = AppTheme.colors.text, textAlign = TextAlign.Center)
                    ErrorMessage(error)
                    if (invite.alreadyMember) {
                        AppButton(stringResource(R.string.invite_alreadyMember), { openSpace(invite.spaceId) }, kind = ButtonKind.PRIMARY)
                    } else {
                        AppButton(stringResource(R.string.invite_accept), kind = ButtonKind.PRIMARY, onClick = {
                            error = null
                            scope.launch {
                                when (val accepted = container.repository.acceptInvite(screen.token)) {
                                    is ApiResult.Success -> {
                                        container.repository.refreshSpaces()
                                        openSpace(accepted.value.id)
                                    }
                                    is ApiResult.Failure -> error = accepted.error
                                }
                            }
                        })
                    }
                }
            }
            LinkText(stringResource(R.string.invite_toHome), { navigator.resetTo(Screen.Home) }, fontSize = FontSizes.sm, color = AppTheme.colors.textMuted)
        }
    }
}
