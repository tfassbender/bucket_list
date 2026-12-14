package com.tfassbender.bucketlist.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.remote.ListDetail
import com.tfassbender.bucketlist.data.remote.SpaceSummary
import com.tfassbender.bucketlist.data.remote.isStatus
import com.tfassbender.bucketlist.data.repo.ListKey
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.domain.Tags
import com.tfassbender.bucketlist.sync.DraftState
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.AppDialog
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.ChangeSubject
import com.tfassbender.bucketlist.ui.common.ChangedBanner
import com.tfassbender.bucketlist.ui.common.CircleIconButton
import com.tfassbender.bucketlist.ui.common.ConfirmDialog
import com.tfassbender.bucketlist.ui.common.ConflictDialog
import com.tfassbender.bucketlist.ui.common.DialogText
import com.tfassbender.bucketlist.ui.common.DoneButton
import com.tfassbender.bucketlist.ui.common.EditBanner
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FaIcon
import com.tfassbender.bucketlist.ui.common.FlushWhenLeaving
import com.tfassbender.bucketlist.ui.common.FormActions
import com.tfassbender.bucketlist.ui.common.ListFieldsEditor
import com.tfassbender.bucketlist.ui.common.ListIcons
import com.tfassbender.bucketlist.ui.common.Loading
import com.tfassbender.bucketlist.ui.common.NotFoundNotice
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.Panel
import com.tfassbender.bucketlist.ui.common.ProgressBar
import com.tfassbender.bucketlist.ui.common.RefreshOnResume
import com.tfassbender.bucketlist.ui.common.SectionToggle
import com.tfassbender.bucketlist.ui.common.SelectField
import com.tfassbender.bucketlist.ui.common.SortableColumn
import com.tfassbender.bucketlist.ui.common.TagChip
import com.tfassbender.bucketlist.ui.common.TopBar
import com.tfassbender.bucketlist.ui.common.currentLocale
import com.tfassbender.bucketlist.ui.common.richText
import com.tfassbender.bucketlist.ui.home.spaceName
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.pageViewModel
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

@Composable
fun ListScreen(screen: Screen.ListPage) {
    val vm = pageViewModel { ListViewModel(it, ListKey(screen.spaceId, screen.listId), screen.startEditing) }
    val navigator = LocalNavigator.current
    val detail by vm.detail.collectAsState()
    val loadError by vm.loadError.collectAsState()
    RefreshOnResume { vm.refresh() }
    FlushWhenLeaving { vm.flushInBackground() }

    val error = loadError
    val current = detail
    if (error != null && error.isStatus(404)) return NotFoundNotice(error) { navigator.resetTo(Screen.Home) }
    if (current == null) {
        if (error != null) Page { ErrorMessage(error) } else Loading()
        return
    }
    ListView(vm, current)
}

private enum class ListDialog { MOVE, DELETE }

@Composable
private fun ListView(vm: ListViewModel, detail: ListDetail) {
    val navigator = LocalNavigator.current
    val colors = AppTheme.colors
    val editing by vm.editing.collectAsState()
    val changes by vm.changes.collectAsState()
    val settingsDraft by vm.settings.collectAsState()
    val settings: DraftState<com.tfassbender.bucketlist.data.remote.ListFields>? = settingsDraft?.state?.collectAsState()?.value
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<ListDialog?>(null) }
    val list = detail.list
    val accent = colors.accent(if (editing && settings != null) settings.draft.color else list.color)

    Page {
        TopBar {
            CircleIconButton(R.drawable.fa_arrow_left, stringResource(R.string.common_back), { navigator.back() })
            if (editing) DoneButton(vm::finishEditing) else CircleIconButton(R.drawable.fa_pen, stringResource(R.string.common_edit), vm::startEditing)
        }
        if (editing) EditBanner(stringResource(R.string.list_editBanner), status = settings?.status)
        ErrorMessage(settings?.error, Modifier.padding(bottom = Dimens.space4))
        if (!changes.isEmpty) ChangedBanner(changes, detail.people, ChangeSubject.LIST, vm::dismissChanges)
        ListHeader(detail, accent)
        if (editing && settings != null) {
            SectionToggle(stringResource(R.string.list_settings), settingsExpanded, { settingsExpanded = !settingsExpanded }, Modifier.padding(top = Dimens.space5, bottom = if (settingsExpanded) Dimens.space3 else 0.dp))
            if (settingsExpanded) {
                Panel {
                    ListFieldsEditor(settings.draft) { fields -> vm.updateSettings { fields } }
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        AppButton(stringResource(R.string.list_move), { dialog = ListDialog.MOVE }, icon = R.drawable.fa_right_left)
                        AppButton(stringResource(R.string.list_delete), { dialog = ListDialog.DELETE }, kind = ButtonKind.DANGER, icon = R.drawable.fa_regular_trash_can)
                    }
                }
            }
        }
        ListBody(vm, detail, editing, accent, changes.changedIds)
    }

    when (dialog) {
        ListDialog.MOVE -> MoveListDialog(vm, onClose = { dialog = null }) { moved ->
            dialog = null
            navigator.replace(Screen.ListPage(moved.spaceId, moved.list.id))
        }
        ListDialog.DELETE -> ConfirmDialog(
            title = stringResource(R.string.list_deleteTitle),
            message = stringResource(R.string.list_deleteMessage, list.title),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { vm.deleteList().also { if (it is ApiResult.Success) navigator.resetTo(Screen.Home) } },
            onClose = { dialog = null },
        )
        null -> Unit
    }
    settings?.conflict?.let { conflict ->
        ConflictDialog(
            changedBy = detail.people[conflict.changedBy] ?: stringResource(R.string.common_someone),
            onKeepMine = vm::keepMine,
            onTakeTheirs = { settingsDraft?.takeTheirs() },
            onClose = { settingsDraft?.dismissConflict() },
        )
    }
}

@Composable
private fun ListHeader(detail: ListDetail, accent: Color) {
    val colors = AppTheme.colors
    val list = detail.list
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space4), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(Dimens.iconTileLg)
                .shadow(12.dp, RoundedCornerShape(Dimens.radiusMd), ambientColor = accent, spotColor = accent)
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) { FaIcon(ListIcons.drawable(list.icon), size = 26.dp, tint = colors.onAccent) }
        Column {
            Text(list.title, fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = colors.text, lineHeight = FontSizes.xl * 1.2)
            if (!list.description.isNullOrEmpty()) Text(list.description, Modifier.padding(top = Dimens.space1), color = colors.textMuted)
            Row(Modifier.padding(top = Dimens.space2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                FaIcon(if (detail.spacePersonal) R.drawable.fa_lock else R.drawable.fa_user_group, size = 11.dp, tint = colors.textMuted)
                Text(spaceName(detail.spaceName, detail.spacePersonal), fontSize = FontSizes.xs, color = colors.textMuted)
            }
        }
    }
}

/** Progress, quick add, tag filter, the open items and the collapsible done section (ListBody.tsx). */
@Composable
private fun ListBody(vm: ListViewModel, detail: ListDetail, editing: Boolean, accent: Color, changedIds: List<String>) {
    val colors = AppTheme.colors
    val navigator = LocalNavigator.current
    val list = detail.list
    val actionError by vm.actionError.collectAsState()
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Item?>(null) }
    val visible = if (tag != null) list.items.filter { tag in it.tags } else list.items
    val open = visible.filter { !it.done }
    val done = visible.filter { it.done }

    Row(Modifier.padding(vertical = Dimens.space5), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
        ProgressBar(list.doneCount, list.itemCount, Modifier.weight(1f), fill = accent)
        Text(richText(stringResource(R.string.list_progressLabel, list.doneCount.toString(), list.itemCount.toString()), accent), fontSize = FontSizes.sm, color = colors.textMuted, maxLines = 1)
    }
    if (editing) {
        val defaultTitle = stringResource(R.string.item_defaultTitle)
        QuickAdd(accent) { title ->
            // A new item usually gets details next, so it opens right away in edit mode.
            vm.add(title.trim().ifEmpty { defaultTitle }).also { result ->
                if (result is ApiResult.Success) navigator.push(Screen.ItemPage(detail.spaceId, list.id, result.value.id, openedFromAdd = true))
            }
        }
    }
    ErrorMessage(actionError, Modifier.padding(bottom = Dimens.space4))
    TagFilter(list.items, tag) { tag = it }
    if (list.items.isEmpty()) Text(stringResource(if (editing) R.string.list_emptyEditing else R.string.list_empty), color = colors.textMuted)

    val row: @Composable (Item, Boolean, (@Composable () -> Unit)?) -> Unit = { item, dragging, handle ->
        ItemRow(
            item = item, editing = editing, accent = accent, changed = item.id in changedIds, dragging = dragging, handle = handle,
            onToggleDone = { vm.setDone(item, !item.done) },
            onOpen = { navigator.push(Screen.ItemPage(detail.spaceId, list.id, item.id)) },
            onDelete = { toDelete = item },
        )
    }
    // Reordering a filtered view would be ambiguous, so drag handles only appear on the unfiltered list.
    if (editing && tag == null) {
        SortableColumn(open, key = { it.id }, handleLabel = { stringResource(R.string.item_dragHandle, it.title) }, onMove = vm::move) { item, dragging, handle ->
            row(item, dragging, handle)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) { open.forEach { row(it, false, null) } }
    }
    if (done.isNotEmpty()) {
        SectionToggle(pluralStringResource(R.plurals.list_doneSection, done.size, done.size.toString()), showDone, { showDone = !showDone }, Modifier.padding(top = Dimens.space5, bottom = Dimens.space3))
        if (showDone) Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) { done.forEach { row(it, false, null) } }
    }

    toDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.item_deleteTitle),
            message = stringResource(R.string.item_deleteMessage, item.title),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { vm.removeItem(item.id) },
            onClose = { toDelete = null },
        )
    }
}

/**
 * One field and Enter (doc/design.md, "Fast capture"); the caller then opens the new item for details.
 * An empty field still adds an item, with a default title (QuickAdd.tsx).
 */
@Composable
private fun QuickAdd(accent: Color, onAdd: suspend (String) -> ApiResult<*>) {
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    fun submit() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            when (val result = onAdd(title)) {
                is ApiResult.Success -> title = ""
                is ApiResult.Failure -> error = result.error
            }
            busy = false
        }
    }
    val label = stringResource(R.string.list_quickAddLabel)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.space4)
            .clip(CircleShape)
            .background(colors.bgElevated)
            .border(Dimens.line, colors.border, CircleShape)
            .padding(start = Dimens.space4, top = Dimens.space1, bottom = Dimens.space1, end = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        Box(Modifier.weight(1f)) {
            if (title.isEmpty()) Text(stringResource(R.string.list_quickAddPlaceholder), color = colors.textFaint)
            BasicTextField(
                value = title,
                onValueChange = { title = it.take(200) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = FontSizes.md),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }
        val addLabel = stringResource(R.string.common_add)
        Box(
            Modifier
                .size(Dimens.touch)
                .clip(CircleShape)
                .background(accent)
                .clickable(role = Role.Button, onClick = ::submit)
                .semantics { contentDescription = addLabel },
            contentAlignment = Alignment.Center,
        ) { FaIcon(R.drawable.fa_plus, tint = colors.onAccent) }
    }
    ErrorMessage(error, Modifier.padding(bottom = Dimens.space4))
}

/** All tags of the list with their counts; tapping one filters the items (TagFilter.tsx). */
@Composable
private fun TagFilter(items: List<Item>, selected: String?, onSelect: (String?) -> Unit) {
    val tags = Tags.counts(items.map { it.tags }, currentLocale())
    if (tags.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Dimens.space4),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FilterChip(pluralStringResource(R.plurals.list_filterAll, items.size, items.size.toString()), selected == null) { onSelect(null) }
        tags.forEach { (tag, count) -> FilterChip("#$tag ($count)", selected == tag) { onSelect(if (selected == tag) null else tag) } }
    }
}

@Composable
private fun FilterChip(text: String, pressed: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (pressed) colors.text else Color.Transparent)
            .border(Dimens.line, if (pressed) colors.text else colors.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space1),
    ) {
        Text(text, color = if (pressed) colors.bg else colors.textMuted, fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/**
 * Read-only: check button and a tap area that opens the item page. Checking off works outside edit mode,
 * because it is the most frequent action on the phone. Edit mode adds the drag handle and delete (ItemRow.tsx).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemRow(
    item: Item,
    editing: Boolean,
    accent: Color,
    changed: Boolean,
    dragging: Boolean,
    handle: (@Composable () -> Unit)?,
    onToggleDone: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Dimens.radiusMd)
    val borderColor = when {
        dragging -> accent
        changed -> colors.sky
        else -> colors.border
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (dragging) Modifier.shadow(12.dp, shape) else Modifier)
            .clip(shape)
            .background(if (item.done && !dragging) Color.Transparent else colors.bgElevated)
            .border(if (changed || dragging) Dimens.lineThick else Dimens.line, borderColor, shape)
            .padding(start = Dimens.space3, top = Dimens.space3, bottom = Dimens.space3, end = if (editing) Dimens.space1 else Dimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        if (editing && handle != null) handle()
        val checkLabel = stringResource(if (item.done) R.string.item_markOpen else R.string.item_markDone, item.title)
        Box(
            Modifier
                .size(Dimens.check)
                .clip(CircleShape)
                .background(if (item.done) colors.mint else Color.Transparent)
                .border(Dimens.lineThick, if (item.done) colors.mint else colors.textMuted, CircleShape)
                .clickable(role = Role.Checkbox, onClick = onToggleDone)
                .semantics { contentDescription = checkLabel },
            contentAlignment = Alignment.Center,
        ) { if (item.done) FaIcon(R.drawable.fa_check, size = 12.dp, tint = colors.onAccent) }
        Row(
            Modifier.weight(1f).heightIn(min = Dimens.check).clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.done) colors.textMuted else colors.text,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                )
                if (item.images.isNotEmpty()) {
                    val photos = pluralStringResource(R.plurals.item_images_rowCount, item.images.size, item.images.size.toString())
                    Row(Modifier.padding(top = Dimens.space1).semantics { contentDescription = photos }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                        FaIcon(R.drawable.fa_camera, size = 11.dp, tint = colors.textFaint)
                        Text(item.images.size.toString(), fontSize = FontSizes.xs, color = colors.textFaint)
                    }
                }
                if (item.tags.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = Dimens.space2), horizontalArrangement = Arrangement.spacedBy(Dimens.space1), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                        item.tags.forEach { TagChip(it, colors.accent(ListStyle.tagColor(it))) }
                    }
                }
            }
            if (!editing) FaIcon(R.drawable.fa_chevron_right, size = 13.dp, tint = colors.textFaint)
        }
        if (editing) {
            val deleteLabel = stringResource(R.string.item_delete, item.title)
            Box(
                Modifier
                    .size(Dimens.touch)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .semantics { contentDescription = deleteLabel },
                contentAlignment = Alignment.Center,
            ) { FaIcon(R.drawable.fa_regular_trash_can, tint = colors.coral) }
        }
    }
}

@Composable
private fun MoveListDialog(vm: ListViewModel, onClose: () -> Unit, onMoved: (ListDetail) -> Unit) {
    val scope = rememberCoroutineScope()
    var targets by remember { mutableStateOf<List<SpaceSummary>?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    LaunchedEffect(Unit) { targets = vm.moveTargets() }
    AppDialog(stringResource(R.string.list_moveTitle), onClose) {
        val options = targets ?: return@AppDialog
        if (options.isEmpty()) {
            DialogText(stringResource(R.string.list_moveNoTarget))
            return@AppDialog
        }
        val selected = targetId ?: options.first().id
        SelectField(
            label = stringResource(R.string.list_moveTarget),
            options = options.map { it.id },
            selected = selected,
            optionLabel = { id -> options.first { it.id == id }.let { spaceName(it.name, it.personal) } },
            onSelect = { targetId = it },
        )
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(stringResource(R.string.list_move), kind = ButtonKind.PRIMARY, onClick = {
                scope.launch {
                    when (val result = vm.moveList(selected)) {
                        is ApiResult.Success -> onMoved(result.value)
                        is ApiResult.Failure -> error = result.error
                    }
                }
            })
        }
    }
}
