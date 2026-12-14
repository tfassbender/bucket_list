package com.tfassbender.bucketlist.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.remote.ItemDetail
import com.tfassbender.bucketlist.data.remote.isStatus
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.domain.Tags
import com.tfassbender.bucketlist.sync.DraftState
import com.tfassbender.bucketlist.ui.common.AppButton
import com.tfassbender.bucketlist.ui.common.ButtonKind
import com.tfassbender.bucketlist.ui.common.ChangeSubject
import com.tfassbender.bucketlist.ui.common.ChangedBanner
import com.tfassbender.bucketlist.ui.common.CircleIconButton
import com.tfassbender.bucketlist.ui.common.ConfirmDialog
import com.tfassbender.bucketlist.ui.common.ConflictDialog
import com.tfassbender.bucketlist.ui.common.DoneButton
import com.tfassbender.bucketlist.ui.common.EditBanner
import com.tfassbender.bucketlist.ui.common.ErrorMessage
import com.tfassbender.bucketlist.ui.common.FaIcon
import com.tfassbender.bucketlist.ui.common.FieldLabel
import com.tfassbender.bucketlist.ui.common.FlushWhenLeaving
import com.tfassbender.bucketlist.ui.common.LabeledField
import com.tfassbender.bucketlist.ui.common.ListIcons
import com.tfassbender.bucketlist.ui.common.Loading
import com.tfassbender.bucketlist.ui.common.NotFoundNotice
import com.tfassbender.bucketlist.ui.common.Page
import com.tfassbender.bucketlist.ui.common.RefreshOnResume
import com.tfassbender.bucketlist.ui.common.SectionTitle
import com.tfassbender.bucketlist.ui.common.TagChip
import com.tfassbender.bucketlist.ui.common.TopBar
import com.tfassbender.bucketlist.ui.common.currentLocale
import com.tfassbender.bucketlist.ui.navigation.LocalNavigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.pageViewModel
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import com.tfassbender.bucketlist.data.repo.ItemKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ItemScreen(screen: Screen.ItemPage) {
    val vm = pageViewModel { ItemViewModel(it, ItemKey(screen.spaceId, screen.listId, screen.itemId), screen.openedFromAdd) }
    val navigator = LocalNavigator.current
    val detail by vm.detail.collectAsState()
    val loadError by vm.loadError.collectAsState()
    RefreshOnResume { vm.refresh() }
    FlushWhenLeaving { vm.flushInBackground() }

    val error = loadError
    val current = detail
    if (error != null && error.isStatus(404)) {
        // A deleted item leads back to its list, a missing list or space to the home page.
        return NotFoundNotice(error) { if (error.code == "ITEM_NOT_FOUND") navigator.back() else navigator.resetTo(Screen.Home) }
    }
    if (current == null) {
        if (error != null) Page { ErrorMessage(error) } else Loading()
        return
    }
    ItemContent(vm, current, screen.openedFromAdd)
}

@Composable
private fun ItemContent(vm: ItemViewModel, detail: ItemDetail, openedFromAdd: Boolean) {
    val navigator = LocalNavigator.current
    val colors = AppTheme.colors
    val accent = colors.accent(detail.listColor)
    val editing by vm.editing.collectAsState()
    val changes by vm.changes.collectAsState()
    val actionError by vm.actionError.collectAsState()
    val editor by vm.editor.collectAsState()
    val state: DraftState<ItemDraft>? = editor?.state?.collectAsState()?.value
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val defaultTitle = stringResource(R.string.item_defaultTitle)
    // Opened right after adding: the default title is selected, so typing replaces it.
    val selectTitle = rememberSaveable { openedFromAdd && detail.item.title == defaultTitle }
    val item = detail.item

    Page {
        TopBar {
            BackPill(detail) { navigator.back() }
            if (editing) DoneButton(vm::finishEditing) else CircleIconButton(R.drawable.fa_pen, stringResource(R.string.common_edit), vm::startEditing)
        }
        if (editing) EditBanner(stringResource(R.string.item_editBanner), status = state?.status)
        ErrorMessage(actionError ?: state?.error, Modifier.padding(bottom = Dimens.space4))
        if (!changes.isEmpty) ChangedBanner(changes, detail.people, ChangeSubject.ITEM, vm::dismissChanges)
        if (editing && state != null) {
            ItemForm(item, state.draft, accent, selectTitle, vm::update, onToggleDone = { vm.setDone(!item.done) })
            ItemGallery(vm, detail, editing = true)
            AppButton(stringResource(R.string.item_deleteAction), { confirmDelete = true }, Modifier.padding(top = Dimens.space6), kind = ButtonKind.DANGER, icon = R.drawable.fa_regular_trash_can)
        } else {
            ItemView(item, detail.people, accent)
            ItemGallery(vm, detail, editing = false)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.item_deleteTitle),
            message = stringResource(R.string.item_deleteMessage, item.title),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { vm.delete().also { if (it is ApiResult.Success) navigator.back() } },
            onClose = { confirmDelete = false },
        )
    }
    state?.conflict?.let { conflict ->
        ConflictDialog(
            changedBy = detail.people[conflict.changedBy] ?: stringResource(R.string.common_someone),
            onKeepMine = vm::keepMine,
            onTakeTheirs = { editor?.takeTheirs() },
            onClose = { editor?.dismissConflict() },
        )
    }
}

/** Back to the list, named with its icon and title (ItemTopBar.tsx, .backPill). */
@Composable
private fun BackPill(detail: ItemDetail, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val label = stringResource(R.string.item_backToList, detail.listTitle)
    Row(
        Modifier
            .widthIn(max = 260.dp)
            .heightIn(min = Dimens.touch)
            .clip(CircleShape)
            .background(colors.bgElevated)
            .border(Dimens.line, colors.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(start = Dimens.space3, end = Dimens.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FaIcon(R.drawable.fa_arrow_left, tint = colors.text)
        Box(Modifier.size(22.dp).clip(CircleShape).background(colors.accent(detail.listColor)), contentAlignment = Alignment.Center) {
            FaIcon(ListIcons.drawable(detail.listIcon), size = 11.dp, tint = colors.onAccent)
        }
        Text(detail.listTitle, color = colors.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The read-only item page (ItemView.tsx). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemView(item: Item, people: Map<String, String>, accent: Color) {
    val colors = AppTheme.colors
    Text(item.title, Modifier.padding(bottom = Dimens.space2), fontSize = FontSizes.xl, fontWeight = FontWeight.Bold, color = colors.text, lineHeight = FontSizes.xl * 1.2)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        val statusColor = if (item.done) colors.mint else colors.textMuted
        Row(
            Modifier.clip(CircleShape).border(Dimens.line, if (item.done) colors.mint else colors.border, CircleShape).padding(horizontal = Dimens.space3, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space1),
        ) {
            FaIcon(if (item.done) R.drawable.fa_circle_check else R.drawable.fa_regular_circle, size = 12.dp, tint = statusColor)
            Text(stringResource(if (item.done) R.string.item_statusDone else R.string.item_statusOpen), color = statusColor, fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold)
        }
        item.tags.forEach { TagChip(it, colors.accent(ListStyle.tagColor(it)), Modifier.align(Alignment.CenterVertically)) }
    }
    if (!item.notes.isNullOrEmpty()) {
        Column(Modifier.padding(top = Dimens.space5)) {
            SectionTitle(stringResource(R.string.item_fields_notes))
            Text(item.notes, color = colors.text)
        }
    }
    Column(Modifier.padding(top = Dimens.space5)) {
        SectionTitle(stringResource(R.string.item_details))
        ItemFacts(item, people, accent)
    }
}

@Composable
private fun ItemFacts(item: Item, people: Map<String, String>, accent: Color) {
    val colors = AppTheme.colors
    val locale = currentLocale()
    val uriHandler = LocalUriHandler.current
    val someone = stringResource(R.string.common_someone)
    val name = { userId: String? -> userId?.let { people[it] } ?: someone }
    val facts = mutableListOf<@Composable () -> Unit>()
    if (item.targetDate != null) facts += {
        Fact(R.drawable.fa_regular_calendar) {
            Text(Format.localDate(item.targetDate, locale), color = colors.text)
            Text(stringResource(R.string.item_fields_targetDate), fontSize = FontSizes.xs, color = colors.textFaint)
        }
    }
    if (item.location != null) facts += { Fact(R.drawable.fa_location_dot) { Text(item.location, color = colors.text) } }
    if (item.link != null && Format.isHttpUrl(item.link)) facts += {
        Fact(R.drawable.fa_link) {
            Text(
                Format.displayUrl(item.link),
                Modifier.clickable(role = Role.Button) { runCatching { uriHandler.openUri(item.link) } },
                color = accent, textDecoration = TextDecoration.Underline,
            )
        }
    }
    if (item.done && item.doneAt != null) facts += {
        Fact(R.drawable.fa_circle_check) { Text(stringResource(R.string.item_doneBy, name(item.doneBy), Format.date(item.doneAt, locale)), color = colors.text) }
    }
    facts += {
        Fact(R.drawable.fa_regular_user) {
            Text(stringResource(R.string.item_addedBy, name(item.createdBy)), color = colors.text)
            val changed = if (item.updatedAt != item.createdAt) " · " + stringResource(R.string.item_changedBy, name(item.updatedBy), Format.date(item.updatedAt, locale)) else ""
            Text(Format.date(item.createdAt, locale) + changed, fontSize = FontSizes.xs, color = colors.textFaint)
        }
    }
    val shape = RoundedCornerShape(Dimens.radiusMd)
    Column(Modifier.fillMaxWidth().background(colors.bgElevated, shape).border(Dimens.line, colors.border, shape)) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) HorizontalDivider(color = colors.border)
            fact()
        }
    }
}

@Composable
private fun Fact(icon: Int, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.space4, vertical = Dimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        Box(Modifier.size(width = Dimens.space5, height = Dimens.space5), contentAlignment = Alignment.Center) { FaIcon(icon, tint = AppTheme.colors.textFaint) }
        Column(Modifier.weight(1f)) { content() }
    }
}

/** Edit mode of the item page. Check-off is sent at once; the other fields save themselves (ItemForm.tsx). */
@Composable
private fun ItemForm(item: Item, draft: ItemDraft, accent: Color, selectTitle: Boolean, onChange: ((ItemDraft) -> ItemDraft) -> Unit, onToggleDone: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.touch + Dimens.space2)
            .clip(CircleShape)
            .background(colors.mint.copy(alpha = 0.14f))
            .border(Dimens.line, colors.mint, CircleShape)
            .clickable(role = Role.Button, onClick = onToggleDone),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FaIcon(if (item.done) R.drawable.fa_rotate_left else R.drawable.fa_check, tint = colors.mint)
        Text(stringResource(if (item.done) R.string.item_markOpenAction else R.string.item_markDoneAction), color = colors.mint, fontWeight = FontWeight.Bold)
    }
    Column(Modifier.padding(top = Dimens.space5), verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
        TitleField(draft.title, accent, selectTitle) { title -> onChange { it.copy(title = title) } }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
            FieldLabel(stringResource(R.string.item_fields_tags))
            TagEditor(draft.tags, accent) { tags -> onChange { it.copy(tags = tags) } }
        }
        LabeledField(stringResource(R.string.item_fields_notes), draft.notes, { notes -> onChange { it.copy(notes = notes) } }, singleLine = false, maxLength = 20000, accent = accent)
        DateField(stringResource(R.string.item_fields_targetDate), draft.targetDate, accent) { date -> onChange { it.copy(targetDate = date) } }
        LabeledField(stringResource(R.string.item_fields_location), draft.location, { location -> onChange { it.copy(location = location) } }, maxLength = 1000, accent = accent)
        LabeledField(
            stringResource(R.string.item_fields_link), draft.link, { link -> onChange { it.copy(link = link) } }, maxLength = 2000, placeholder = "https://",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), accent = accent,
        )
    }
}

/** The title input; [select] focuses it with the text selected, so typing replaces a default title. */
@Composable
private fun TitleField(title: String, accent: Color, select: Boolean, onChange: (String) -> Unit) {
    val colors = AppTheme.colors
    var value by remember { mutableStateOf(TextFieldValue(title, if (select) TextRange(0, title.length) else TextRange(title.length))) }
    if (value.text != title) value = value.copy(text = title, selection = TextRange(title.length))
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(select) { if (select) focus.requestFocus() }
    val shape = RoundedCornerShape(Dimens.radiusSm)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(stringResource(R.string.item_fields_title))
        BasicTextField(
            value = value,
            onValueChange = {
                value = it.copy(text = it.text.take(200))
                if (value.text != title) onChange(value.text)
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.touch)
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .background(colors.bg, shape)
                .border(Dimens.line, if (focused) accent else colors.border, shape)
                .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
            singleLine = true,
            textStyle = TextStyle(color = colors.text, fontSize = FontSizes.lg, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(accent),
        )
    }
}

/** Tags are added with Enter or a comma, removed with their x or Backspace in the empty input (TagEditor.tsx). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditor(tags: List<String>, accent: Color, onChange: (List<String>) -> Unit) {
    val colors = AppTheme.colors
    var input by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    fun commit(text: String = input) {
        onChange(Tags.add(tags, text))
        input = ""
    }
    val shape = RoundedCornerShape(Dimens.radiusSm)
    FlowRow(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.touch)
            .background(colors.bg, shape)
            .border(Dimens.line, if (focused) accent else colors.border, shape)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            val removeLabel = stringResource(R.string.item_removeTag, tag)
            TagChip(tag, colors.accent(ListStyle.tagColor(tag))) {
                Box(Modifier.clickable(role = Role.Button) { onChange(tags - tag) }.semantics { contentDescription = removeLabel }) {
                    FaIcon(R.drawable.fa_xmark, size = 11.dp)
                }
            }
        }
        Box(Modifier.weight(1f).widthIn(min = 96.dp)) {
            if (input.isEmpty()) Text(stringResource(R.string.item_addTagPlaceholder), color = colors.textFaint)
            BasicTextField(
                value = input,
                onValueChange = { text ->
                    if (',' in text) commit(text.substringBefore(',')) else input = text
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        if (focused && !it.isFocused && input.isNotBlank()) commit()
                        focused = it.isFocused
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.key == Key.Backspace && input.isEmpty() && tags.isNotEmpty()) {
                            onChange(tags.dropLast(1))
                            true
                        } else false
                    },
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = FontSizes.md),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
            )
        }
    }
}

/** The target date: shown localized, picked in a date picker, removable (the web's `<input type="date">`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: String, accent: Color, onChange: (String) -> Unit) {
    val colors = AppTheme.colors
    val locale = currentLocale()
    var picking by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(Dimens.radiusSm)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(label)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.touch)
                .clip(shape)
                .background(colors.bg)
                .border(Dimens.line, colors.border, shape)
                .clickable(role = Role.Button) { picking = true }
                .padding(start = Dimens.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (value.isEmpty()) "" else Format.localDate(value, locale), Modifier.weight(1f), color = colors.text)
            if (value.isNotEmpty()) {
                val clearLabel = stringResource(R.string.app_item_clearDate)
                Box(Modifier.size(Dimens.touch).clickable(role = Role.Button) { onChange("") }.semantics { contentDescription = clearLabel }, contentAlignment = Alignment.Center) {
                    FaIcon(R.drawable.fa_xmark, size = 13.dp, tint = colors.textMuted)
                }
            }
            Box(Modifier.size(Dimens.touch), contentAlignment = Alignment.Center) { FaIcon(R.drawable.fa_regular_calendar, tint = colors.textMuted) }
        }
    }
    if (picking) {
        val initial = runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    picking = false
                }) { Text(stringResource(R.string.app_ok), color = accent) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel), color = colors.textMuted) } },
            colors = DatePickerDefaults.colors(containerColor = colors.bgElevated),
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = colors.bgElevated,
                    selectedDayContainerColor = accent,
                    selectedDayContentColor = colors.onAccent,
                    todayDateBorderColor = accent,
                    todayContentColor = accent,
                ),
            )
        }
    }
}
