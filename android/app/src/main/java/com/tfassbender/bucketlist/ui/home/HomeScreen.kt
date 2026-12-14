package com.tfassbender.bucketlist.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.data.remote.ListSummary
import com.tfassbender.bucketlist.data.remote.SpaceDetail
import com.tfassbender.bucketlist.data.remote.SpaceSummary
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.AppDialog
import com.tfassbender.bucketlist.ui.common.Avatar
import com.tfassbender.bucketlist.ui.common.AvatarStack
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.CircleIconButton
import com.tfassbender.bucketlist.ui.common.DialogText
import com.tfassbender.bucketlist.ui.common.DoneButton
import com.tfassbender.bucketlist.ui.common.EditBanner
import com.tfassbender.bucketlist.ui.common.ErrorBox
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FaIcon
import com.tfassbender.bucketlist.ui.common.FormActions
import com.tfassbender.bucketlist.ui.common.LabeledField
import com.tfassbender.bucketlist.ui.common.ListFieldsEditor
import com.tfassbender.bucketlist.ui.common.ListIcons
import com.tfassbender.bucketlist.ui.common.Loading
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.ProgressBar
import com.tfassbender.bucketlist.ui.common.RefreshOnResume
import com.tfassbender.bucketlist.ui.common.SortableColumn
import com.tfassbender.bucketlist.ui.common.TopBar
import com.tfassbender.bucketlist.ui.common.richText
import com.tfassbender.bucketlist.ui.invite.inviteTokenFrom
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.pageViewModel
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

private enum class HomeDialog { CREATE_SPACE, CREATE_LIST, JOIN }

/** A personal space has no stored name (`""`); it is shown with a translated label (spaceName.ts). */
@Composable
fun spaceName(name: String, personal: Boolean): String = if (personal) stringResource(R.string.space_personal) else name

@Composable
fun HomeScreen() {
    val vm = pageViewModel { HomeViewModel(it) }
    val navigator = LocalNavigator.current
    val me by com.tfassbender.bucketlist.ui.common.LocalContainer.current.auth.me.collectAsState()
    val spaces by vm.spaces.collectAsState()
    val current by vm.current.collectAsState()
    val space by vm.space.collectAsState()
    val spacesError by vm.spacesError.collectAsState()
    val spaceError by vm.spaceError.collectAsState()
    var dialog by rememberSaveable { mutableStateOf<HomeDialog?>(null) }
    RefreshOnResume { vm.refresh() }

    val spaceList = spaces
    val currentSpace = current
    val account = me
    if (spaceList == null || currentSpace == null || account == null) {
        if (spacesError != null && spaceList == null) Page { ErrorMessage(spacesError) } else Loading()
        return
    }

    Page {
        TopBar {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Image(painterResource(R.drawable.brand_icon), contentDescription = null, Modifier.size(Dimens.iconTile))
                Text(stringResource(R.string.app_name), fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = AppTheme.colors.text, letterSpacing = 0.01.em)
            }
            val accountLabel = stringResource(R.string.account_title)
            Box(Modifier.clip(CircleShape).clickable(role = Role.Button) { navigator.push(Screen.Account) }.semantics { contentDescription = accountLabel }) {
                Avatar(account.userId, account.displayName)
            }
        }
        Text(
            stringResource(R.string.home_greeting, account.displayName),
            Modifier.padding(top = Dimens.space2, bottom = Dimens.space4),
            fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = AppTheme.colors.text, lineHeight = 31.sp,
        )
        SpaceSwitcher(
            spaces = spaceList,
            current = currentSpace,
            onSelect = vm::select,
            onCreateSpace = { dialog = HomeDialog.CREATE_SPACE },
            onInvite = { navigator.push(Screen.SpaceSettings(currentSpace.id, autoInvite = true)) },
            onSettings = { navigator.push(Screen.SpaceSettings(currentSpace.id)) },
            onJoin = { dialog = HomeDialog.JOIN },
        )
        ErrorMessage(spaceError, Modifier.padding(top = Dimens.space4))
        space?.takeIf { it.id == currentSpace.id }?.let { detail ->
            androidx.compose.runtime.key(detail.id) { SpaceContent(detail, vm, onNewList = { dialog = HomeDialog.CREATE_LIST }) }
        }
    }

    when (dialog) {
        HomeDialog.CREATE_SPACE -> CreateSpaceDialog(vm, onClose = { dialog = null })
        HomeDialog.CREATE_LIST -> CreateListDialog(
            onCreate = { vm.createList(currentSpace.id, it) },
            onCreated = { created ->
                dialog = null
                navigator.push(Screen.ListPage(created.spaceId, created.list.id))
            },
            onClose = { dialog = null },
        )
        HomeDialog.JOIN -> JoinInviteDialog(onJoin = { token -> dialog = null; navigator.push(Screen.Invite(token)) }, onClose = { dialog = null })
        null -> Unit
    }
}

/** Edit mode only reorders the lists; it is per space, so switching spaces leaves it (the key above). */
@Composable
private fun SpaceContent(space: SpaceDetail, vm: HomeViewModel, onNewList: () -> Unit) {
    val colors = AppTheme.colors
    val navigator = LocalNavigator.current
    var editing by rememberSaveable(space.id) { mutableStateOf(false) }
    val reorderError by vm.reorderError.collectAsState()
    val total = space.lists.sumOf { it.itemCount }
    val done = space.lists.sumOf { it.doneCount }
    val canSort = space.lists.size > 1

    Text(richText(stringResource(R.string.home_progress, done.toString(), total.toString()), colors.mint), Modifier.padding(top = Dimens.space4), color = colors.textMuted, fontSize = FontSizes.sm)
    ProgressBar(done, total, Modifier.fillMaxWidth().padding(top = Dimens.space2, bottom = Dimens.space5))
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.touch).padding(bottom = Dimens.space3),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.home_lists).uppercase(), fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold, letterSpacing = 0.08.em, color = colors.textMuted)
        if (editing) {
            DoneButton({ editing = false })
        } else if (canSort) {
            CircleIconButton(R.drawable.fa_pen, stringResource(R.string.home_sortLists), { editing = true })
        }
    }
    if (editing) EditBanner(stringResource(R.string.home_editBanner))
    ErrorMessage(reorderError, Modifier.padding(bottom = Dimens.space3))
    if (space.lists.isEmpty()) Text(stringResource(R.string.home_noLists), Modifier.padding(bottom = Dimens.space3), color = colors.textMuted)
    val open = { list: ListSummary -> navigator.push(Screen.ListPage(space.id, list.id)) }
    if (editing) {
        SortableColumn(
            items = space.lists,
            key = { it.id },
            handleLabel = { stringResource(R.string.home_dragHandle, it.title) },
            onMove = { id, afterId -> vm.reorder(space.id, id, afterId) },
        ) { list, dragging, handle ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                handle()
                ListRow(list, Modifier.weight(1f), dragging) { open(list) }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
            space.lists.forEach { list -> ListRow(list) { open(list) } }
        }
        Spacer8()
        NewListRow(onNewList)
    }
}

@Composable
private fun Spacer8() = Box(Modifier.height(Dimens.space2))

/** A list as a full-width row: icon tile, title, one-line description, count and a progress line (ListRow.tsx). */
@Composable
fun ListRow(list: ListSummary, modifier: Modifier = Modifier, dragging: Boolean = false, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val accent = colors.accent(list.color)
    val shape = RoundedCornerShape(Dimens.radiusMd)
    val complete = list.itemCount > 0 && list.doneCount == list.itemCount
    val fraction = Format.percent(list.doneCount, list.itemCount) / 100f
    Box(
        modifier
            .fillMaxWidth()
            .then(if (dragging) Modifier.shadow(12.dp, shape) else Modifier)
            .clip(shape)
            .background(colors.bgElevated)
            .border(BorderStroke(Dimens.line, if (dragging) accent else colors.border), shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Dimens.space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
        ) {
            Box(Modifier.size(Dimens.iconTile).clip(RoundedCornerShape(Dimens.radiusSm)).background(accent), contentAlignment = Alignment.Center) {
                FaIcon(ListIcons.drawable(list.icon), size = 18.dp, tint = colors.onAccent)
            }
            Column(Modifier.weight(1f)) {
                Text(list.title, fontWeight = FontWeight.Bold, color = colors.text)
                if (!list.description.isNullOrEmpty()) {
                    Text(list.description, color = colors.textMuted, fontSize = FontSizes.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val progressLabel = stringResource(R.string.list_progress, list.doneCount.toString(), list.itemCount.toString())
            Row(Modifier.semantics { contentDescription = progressLabel }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${list.doneCount}/${list.itemCount}", color = accent, fontWeight = FontWeight.Bold, fontSize = FontSizes.sm)
                if (complete) FaIcon(R.drawable.fa_check, size = 12.dp, tint = accent)
            }
            FaIcon(R.drawable.fa_chevron_right, size = 13.dp, tint = colors.textFaint)
        }
        if (fraction > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(fraction).height(Dimens.progressThin).background(accent))
        }
    }
}

/** The dashed "+ Neue Liste" row at the end. */
@Composable
private fun NewListRow(onClick: () -> Unit) {
    val colors = AppTheme.colors
    val radius = with(androidx.compose.ui.platform.LocalDensity.current) { Dimens.radiusMd.toPx() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.space6)
            .heightIn(min = Dimens.iconTile + Dimens.space5)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .drawBehind {
                drawRoundRect(
                    color = colors.border,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                    topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()),
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Dimens.space3),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FaIcon(R.drawable.fa_plus, tint = colors.textMuted)
        Text(stringResource(R.string.home_newList), color = colors.textMuted, fontWeight = FontWeight.SemiBold)
    }
}

/** The button with the current space; opens a bottom sheet with all spaces and actions (SpaceSwitcher.tsx). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpaceSwitcher(
    spaces: List<SpaceSummary>,
    current: SpaceSummary,
    onSelect: (String) -> Unit,
    onCreateSpace: () -> Unit,
    onInvite: () -> Unit,
    onSettings: () -> Unit,
    onJoin: () -> Unit,
) {
    val colors = AppTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(Dimens.radiusMd)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bgElevated)
            .border(Dimens.line, colors.border, shape)
            .clickable(role = Role.Button) { open = true }
            .padding(Dimens.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        SpaceLead(current)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.space_eyebrow).uppercase(), fontSize = FontSizes.xs, letterSpacing = 0.08.em, color = colors.textMuted)
            Text(spaceName(current.name, current.personal), fontSize = FontSizes.lg, fontWeight = FontWeight.Bold, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FaIcon(R.drawable.fa_chevron_down, tint = colors.textMuted)
    }
    if (!open) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val run = { action: () -> Unit ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            open = false
            action()
        }
        Unit
    }
    ModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = sheetState,
        containerColor = colors.bgElevated,
        scrimColor = colors.backdrop,
        dragHandle = { Box(Modifier.padding(top = Dimens.space3, bottom = Dimens.space2).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(colors.border)) },
    ) {
        Column(Modifier.padding(start = Dimens.space4, end = Dimens.space4, bottom = Dimens.space5)) {
            Text(stringResource(R.string.space_switch).uppercase(), Modifier.padding(bottom = Dimens.space2), fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold, letterSpacing = 0.08.em, color = colors.textMuted)
            spaces.forEach { space -> SpaceOption(space, space.id == current.id) { run { onSelect(space.id) } } }
            HorizontalDivider(Modifier.padding(vertical = Dimens.space2), color = colors.border)
            SwitcherAction(R.drawable.fa_plus, stringResource(R.string.space_create)) { run(onCreateSpace) }
            if (!current.personal) SwitcherAction(R.drawable.fa_user_plus, stringResource(R.string.space_invite)) { run(onInvite) }
            SwitcherAction(R.drawable.fa_right_to_bracket, stringResource(R.string.app_invite_join)) { run(onJoin) }
            SwitcherAction(R.drawable.fa_gear, stringResource(R.string.space_settings)) { run(onSettings) }
        }
    }
}

@Composable
private fun SpaceLead(space: SpaceSummary) {
    val colors = AppTheme.colors
    Box(Modifier.width(Dimens.iconTile + Dimens.space5), contentAlignment = Alignment.Center) {
        if (space.personal) {
            Box(Modifier.size(Dimens.avatar).clip(CircleShape).background(colors.bgElevated2), contentAlignment = Alignment.Center) {
                FaIcon(R.drawable.fa_lock, size = 14.dp, tint = colors.textMuted)
            }
        } else {
            AvatarStack(space.members)
        }
    }
}

@Composable
private fun SpaceOption(space: SpaceSummary, current: Boolean, onSelect: () -> Unit) {
    val colors = AppTheme.colors
    val who = if (space.personal) stringResource(R.string.space_onlyYou) else pluralStringResource(R.plurals.space_memberCount, space.members.size, space.members.size.toString())
    val lists = pluralStringResource(R.plurals.space_listCount, space.listCount, space.listCount.toString())
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (current) colors.bgElevated2 else colors.bgElevated)
            .clickable(role = Role.Button, onClick = onSelect)
            .padding(vertical = Dimens.space3, horizontal = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        SpaceLead(space)
        Column(Modifier.weight(1f)) {
            Text(spaceName(space.name, space.personal), fontWeight = FontWeight.SemiBold, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$who · $lists", fontSize = FontSizes.xs, color = colors.textMuted)
        }
        if (current) {
            val label = stringResource(R.string.space_current)
            FaIcon(R.drawable.fa_check, Modifier.padding(end = Dimens.space2), tint = colors.mint, contentDescription = label)
        }
    }
}

@Composable
private fun SwitcherAction(icon: Int, label: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Dimens.space3, horizontal = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        Box(Modifier.width(Dimens.iconTile + Dimens.space5), contentAlignment = Alignment.Center) { FaIcon(icon, tint = colors.textMuted) }
        Text(label, color = colors.textMuted)
    }
}

@Composable
private fun CreateSpaceDialog(vm: HomeViewModel, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var busy by remember { mutableStateOf(false) }
    AppDialog(stringResource(R.string.space_createTitle), onClose) {
        LabeledField(stringResource(R.string.space_name), name, { name = it }, maxLength = 50)
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(stringResource(R.string.common_create), kind = ButtonKind.PRIMARY, enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    when (val result = vm.createSpace(name)) {
                        is ApiResult.Success -> onClose()
                        is ApiResult.Failure -> {
                            error = result.error
                            busy = false
                        }
                    }
                }
            })
        }
    }
}

@Composable
private fun CreateListDialog(
    onCreate: suspend (ListFields) -> ApiResult<com.tfassbender.bucketlist.data.remote.ListDetail>,
    onCreated: (com.tfassbender.bucketlist.data.remote.ListDetail) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var fields by remember { mutableStateOf(ListFields("", "", ListStyle.DEFAULT_ICON, ListStyle.DEFAULT_COLOR)) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var busy by remember { mutableStateOf(false) }
    AppDialog(stringResource(R.string.list_createTitle), onClose) {
        ListFieldsEditor(fields) { fields = it }
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(stringResource(R.string.common_create), kind = ButtonKind.PRIMARY, enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    when (val result = onCreate(fields.copy(description = Format.emptyToNull(fields.description.orEmpty())))) {
                        is ApiResult.Success -> onCreated(result.value)
                        is ApiResult.Failure -> {
                            error = result.error
                            busy = false
                        }
                    }
                }
            })
        }
    }
}

/** Joining by pasting an invite link or its token (app only: the web app opens the link itself). */
@Composable
private fun JoinInviteDialog(onJoin: (String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    AppDialog(stringResource(R.string.app_invite_joinTitle), onClose) {
        DialogText(stringResource(R.string.app_invite_joinHint))
        LabeledField(stringResource(R.string.app_invite_joinField), text, { text = it; invalid = false },
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri))
        if (invalid) ErrorBox(stringResource(R.string.app_invite_joinInvalid))
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(stringResource(R.string.app_invite_joinSubmit), kind = ButtonKind.PRIMARY, onClick = {
                val token = inviteTokenFrom(text)
                if (token == null) invalid = true else onJoin(token)
            })
        }
    }
}
