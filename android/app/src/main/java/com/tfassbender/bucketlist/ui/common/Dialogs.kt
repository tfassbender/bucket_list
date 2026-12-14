package com.tfassbender.bucketlist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch

/**
 * A dialog as on the web app's phones (Dialog.module.css): a sheet at the bottom with rounded top corners
 * over a dimmed backdrop. Closed by tapping the backdrop or the back button.
 */
@Composable
fun AppDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.backdrop)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val shape = RoundedCornerShape(topStart = Dimens.radiusLg, topEnd = Dimens.radiusLg)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .clip(shape)
                    .background(colors.bgElevated)
                    .border(Dimens.line, colors.border, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState())
                    .padding(start = Dimens.space4, end = Dimens.space4, top = Dimens.space4, bottom = Dimens.space5),
                verticalArrangement = Arrangement.spacedBy(Dimens.space4),
            ) {
                Text(title, fontSize = FontSizes.lg, fontWeight = FontWeight.Bold, color = colors.text)
                content()
            }
        }
    }
}

@Composable
fun DialogText(text: String) {
    Text(text, color = AppTheme.colors.textMuted)
}

/** Buttons at the right end, wrapping on narrow screens (.formActions). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormActions(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) { content() }
}

/** Every delete goes through this dialog (doc/accounts_and_sharing.md, "Deleting"); ConfirmDialog.tsx. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: suspend () -> ApiResult<*>,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    AppDialog(title, onClose) {
        DialogText(message)
        ErrorMessage(error)
        FormActions {
            AppButton(stringResource(R.string.common_cancel), onClose)
            AppButton(confirmLabel, kind = ButtonKind.DANGER, enabled = !busy, onClick = {
                busy = true
                error = null
                scope.launch {
                    when (val result = onConfirm()) {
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

/** Shown when the user and someone else changed the same field (doc/sync.md, "Handling a conflict"). */
@Composable
fun ConflictDialog(changedBy: String, onKeepMine: () -> Unit, onTakeTheirs: () -> Unit, onClose: () -> Unit) {
    AppDialog(stringResource(R.string.conflict_title), onClose) {
        DialogText(stringResource(R.string.conflict_message, changedBy))
        FormActions {
            AppButton(stringResource(R.string.conflict_takeTheirs), onTakeTheirs)
            AppButton(stringResource(R.string.conflict_keepMine), onKeepMine, kind = ButtonKind.PRIMARY)
        }
    }
}

/** A labelled choice, the web's `<select>`: shows the chosen option, opens a menu with all options. */
@Composable
fun <T> SelectField(label: String, options: List<T>, selected: T, optionLabel: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    var open by remember { mutableStateOf(false) }
    var fieldWidth by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shape = RoundedCornerShape(Dimens.radiusSm)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(label)
        Box {
            androidx.compose.foundation.layout.Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.touch)
                    .onSizeChanged { fieldWidth = it.width }
                    .clip(shape)
                    .background(colors.bg)
                    .border(Dimens.line, colors.border, shape)
                    .clickable(role = Role.DropdownList) { open = true }
                    .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(optionLabel(selected), Modifier.weight(1f), color = colors.text)
                FaIcon(R.drawable.fa_chevron_down, size = 12.dp, tint = colors.textMuted)
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.width(with(density) { fieldWidth.toDp() }),
                containerColor = colors.bgElevated,
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option), color = colors.text, fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal) },
                        onClick = {
                            open = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}
