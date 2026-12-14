package com.tfassbender.bucketlist.ui.space

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.InviteCreated
import com.tfassbender.bucketlist.data.remote.Member
import com.tfassbender.bucketlist.data.remote.SpaceDetail
import com.tfassbender.bucketlist.data.remote.errorOrNull
import com.tfassbender.bucketlist.data.remote.isStatus
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.AppDialog
import com.tfassbender.bucketlist.ui.common.AppInput
import com.tfassbender.bucketlist.ui.common.Avatar
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.CircleIconButton
import com.tfassbender.bucketlist.ui.common.DialogText
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FieldLabel
import com.tfassbender.bucketlist.ui.common.FormActions
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.Loading
import com.tfassbender.bucketlist.ui.common.MutedText
import com.tfassbender.bucketlist.ui.common.NotFoundNotice
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.Panel
import com.tfassbender.bucketlist.ui.common.RefreshOnResume
import com.tfassbender.bucketlist.ui.common.SectionTitle
import com.tfassbender.bucketlist.ui.common.SelectField
import com.tfassbender.bucketlist.ui.common.TopBar
import com.tfassbender.bucketlist.ui.common.currentLocale
import com.tfassbender.bucketlist.ui.home.spaceName
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

/** Rename the space, see its members, invite people, leave it (SpaceSettingsPage.tsx). */
@Composable
fun SpaceSettingsScreen(screen: Screen.SpaceSettings) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val space by remember(screen.spaceId) { container.repository.space(screen.spaceId) }.collectAsState(container.repository.cachedSpace(screen.spaceId))
    var loadError by remember { mutableStateOf<ApiError?>(null) }
    RefreshOnResume { scope.launch { loadError = container.repository.refreshSpace(screen.spaceId).errorOrNull() } }

    val error = loadError
    val detail = space
    if (error != null && error.isStatus(404)) return NotFoundNotice(error) { navigator.resetTo(Screen.Home) }
    if (detail == null) {
        if (error != null) Page { ErrorMessage(error) } else Loading()
        return
    }
    Page {
        TopBar { CircleIconButton(R.drawable.fa_arrow_left, stringResource(R.string.common_back), { navigator.back() }) }
        Text(
            stringResource(R.string.space_settingsTitle, spaceName(detail.name, detail.personal)),
            fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = AppTheme.colors.text,
        )
        if (detail.personal) {
            MutedText(stringResource(R.string.space_personalHint), Modifier.padding(top = Dimens.space5))
        } else {
            RenameSection(detail)
        }
        MembersSection(detail)
        if (!detail.personal) {
            InviteSection(detail.id, screen.autoInvite)
            LeaveSection(detail)
        }
    }
}

@Composable
private fun RenameSection(space: SpaceDetail) {
    val repository = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(space.id) { mutableStateOf(space.name) }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    Column(Modifier.padding(top = Dimens.space5), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(stringResource(R.string.space_name))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
            AppInput(name, { name = it; saved = false }, Modifier.weight(1f), maxLength = 50)
            AppButton(stringResource(R.string.common_save), kind = ButtonKind.PRIMARY, enabled = name.trim() != space.name, onClick = {
                error = null
                scope.launch {
                    when (val result = repository.renameSpace(space.id, name)) {
                        is ApiResult.Success -> {
                            saved = true
                            repository.refreshSpaces()
                        }
                        is ApiResult.Failure -> error = result.error
                    }
                }
            })
        }
        if (saved) MutedText(stringResource(R.string.common_saved))
        ErrorMessage(error)
    }
}

@Composable
private fun MembersSection(space: SpaceDetail) {
    val colors = AppTheme.colors
    val me by LocalContainer.current.auth.me.collectAsState()
    Column(Modifier.padding(top = Dimens.space5)) {
        SectionTitle(pluralStringResource(R.plurals.space_members, space.members.size, space.members.size.toString()))
        val shape = RoundedCornerShape(Dimens.radiusMd)
        Column(Modifier.fillMaxWidth().background(colors.bgElevated, shape).border(Dimens.line, colors.border, shape)) {
            space.members.forEachIndexed { index, member ->
                if (index > 0) HorizontalDivider(color = colors.border)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Dimens.space4, vertical = Dimens.space3),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
                ) {
                    Avatar(member.userId, member.displayName, ringColor = colors.bgElevated)
                    val you = if (member.userId == me?.userId) " " + stringResource(R.string.space_you) else ""
                    Text(member.displayName + you, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = colors.text)
                    Text(roleLabel(member).uppercase(), fontSize = FontSizes.xs, letterSpacing = 0.08.em, color = colors.textMuted)
                }
            }
        }
    }
}

@Composable
private fun roleLabel(member: Member): String =
    stringResource(if (member.isOwner) R.string.space_role_OWNER else R.string.space_role_MEMBER)

/** Single-use invite links (doc/accounts_and_sharing.md), shared through any messenger (InviteSection.tsx). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InviteSection(spaceId: String, autoCreate: Boolean) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = currentLocale()
    var invite by remember { mutableStateOf<InviteCreated?>(null) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var copied by remember { mutableStateOf(false) }
    var autoCreated by rememberSaveable { mutableStateOf(false) }
    val shareTitle = stringResource(R.string.invite_shareTitle)

    fun create() {
        error = null
        copied = false
        scope.launch {
            when (val result = container.repository.createInvite(spaceId)) {
                is ApiResult.Success -> invite = result.value
                is ApiResult.Failure -> error = result.error
            }
        }
    }
    // Coming from "invite members" in the space switcher: create the link right away (once).
    LaunchedEffect(autoCreate) {
        if (autoCreate && !autoCreated) {
            autoCreated = true
            create()
        }
    }

    // The same link as the web app's (`<origin>/invite/<token>`): the server also serves the web app.
    val link = invite?.let { container.baseUrl.trimEnd('/') + "/invite/" + it.token }.orEmpty()
    Column(Modifier.padding(top = Dimens.space5)) {
        SectionTitle(stringResource(R.string.invite_sectionTitle))
        Panel {
            MutedText(stringResource(R.string.invite_hint))
            invite?.let {
                AppInput(link, {}, Modifier.fillMaxWidth(), contentDescription = stringResource(R.string.invite_link))
                MutedText(stringResource(R.string.invite_expires, Format.date(it.expiresAt, locale)))
            }
            ErrorMessage(error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                if (invite != null) {
                    AppButton(stringResource(if (copied) R.string.invite_copied else R.string.invite_copy), kind = ButtonKind.PRIMARY, icon = R.drawable.fa_copy, onClick = {
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(shareTitle, link))
                        copied = true
                    })
                    AppButton(stringResource(R.string.invite_share), icon = R.drawable.fa_share_nodes, onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link).putExtra(Intent.EXTRA_SUBJECT, shareTitle)
                        context.startActivity(Intent.createChooser(send, shareTitle))
                    })
                }
                AppButton(
                    stringResource(if (invite != null) R.string.invite_createAnother else R.string.invite_create),
                    ::create,
                    kind = if (invite != null) ButtonKind.DEFAULT else ButtonKind.PRIMARY,
                    icon = R.drawable.fa_user_plus,
                )
            }
        }
    }
}

@Composable
private fun LeaveSection(space: SpaceDetail) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(top = Dimens.space5)) {
        AppButton(stringResource(R.string.space_leave), { open = true }, kind = ButtonKind.DANGER, icon = R.drawable.fa_right_from_bracket)
    }
    if (open) LeaveDialog(space) { open = false }
}

/**
 * Leaving rules (doc/accounts_and_sharing.md, "Leaving a space"): the owner hands the space over to another
 * member; the last member leaving deletes the space with all its lists (LeaveSection.tsx).
 */
@Composable
private fun LeaveDialog(space: SpaceDetail, onClose: () -> Unit) {
    val container = LocalContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val me by container.auth.me.collectAsState()
    val others = space.members.filter { it.userId != me?.userId }
    val mustTransfer = space.myRole == Member.ROLE_OWNER && others.isNotEmpty()
    var newOwnerId by rememberSaveable { mutableStateOf(others.firstOrNull()?.userId.orEmpty()) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    val message = when {
        others.isEmpty() -> stringResource(R.string.space_leaveLastMember)
        mustTransfer -> stringResource(R.string.space_leaveOwner)
        else -> stringResource(R.string.space_leaveMember)
    }
    AppDialog(stringResource(R.string.space_leaveTitle, space.name), onClose) {
        DialogText(message)
        if (mustTransfer) {
            SelectField(
                label = stringResource(R.string.space_newOwner),
                options = others.map { it.userId },
                selected = newOwnerId,
                optionLabel = { id -> others.firstOrNull { it.userId == id }?.displayName.orEmpty() },
                onSelect = { newOwnerId = it },
            )
        }
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(stringResource(if (others.isEmpty()) R.string.space_leaveAndDelete else R.string.space_leave), kind = ButtonKind.DANGER, onClick = {
                scope.launch {
                    when (val result = container.repository.leaveSpace(space.id, if (mustTransfer) newOwnerId else null)) {
                        is ApiResult.Success -> {
                            // Navigate first: this dialog's scope ends with the page. The rest outlives it.
                            navigator.resetTo(Screen.Home)
                            container.appScope.launch {
                                container.preferences.setCurrentSpaceId(null)
                                container.repository.refreshSpaces()
                            }
                        }
                        is ApiResult.Failure -> error = result.error
                    }
                }
            })
        }
    }
}
