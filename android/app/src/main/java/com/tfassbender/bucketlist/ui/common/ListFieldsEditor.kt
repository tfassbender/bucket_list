package com.tfassbender.bucketlist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens

/** Title, description, icon and color of a list; used when creating and when editing a list (ListFieldsEditor.tsx). */
@Composable
fun ListFieldsEditor(value: ListFields, onChange: (ListFields) -> Unit) {
    val accent = AppTheme.colors.accent(value.color)
    LabeledField(stringResource(R.string.list_fields_title), value.title, { onChange(value.copy(title = it)) }, maxLength = 100, accent = accent)
    LabeledField(
        stringResource(R.string.list_fields_description), value.description.orEmpty(), { onChange(value.copy(description = it)) },
        singleLine = false, maxLength = 2000, accent = accent,
    )
    IconPicker(value.icon, value.color) { onChange(value.copy(icon = it)) }
    ColorPicker(value.color) { onChange(value.copy(color = it)) }
}

@Composable
private fun IconPicker(icon: String, color: String, onSelect: (String) -> Unit) {
    val colors = AppTheme.colors
    val accent = colors.accent(color)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(stringResource(R.string.list_fields_icon))
        // grid-template-columns: repeat(auto-fill, minmax(44px, 1fr)) with an 8 px gap
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = maxOf(1, ((maxWidth + Dimens.space2) / (Dimens.iconTile + Dimens.space2)).toInt())
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                ListStyle.ICONS.chunked(columns).forEach { rowIcons ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        rowIcons.forEach { name ->
                            val chosen = name == icon
                            val label = stringResource(ListIcons.label(name))
                            val shape = RoundedCornerShape(Dimens.radiusSm)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(shape)
                                    .background(if (chosen) accent else colors.bg)
                                    .border(Dimens.line, if (chosen) accent else colors.border, shape)
                                    .clickable(role = Role.RadioButton) { onSelect(name) }
                                    .semantics { contentDescription = label; selected = chosen },
                                contentAlignment = Alignment.Center,
                            ) {
                                FaIcon(ListIcons.drawable(name), size = 18.dp, tint = if (chosen) colors.onAccent else colors.textMuted)
                            }
                        }
                        repeat(columns - rowIcons.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(color: String, onSelect: (String) -> Unit) {
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(stringResource(R.string.list_fields_color))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
            ListStyle.COLORS.forEach { name ->
                val chosen = name == color
                val label = stringResource(ListColors.label(name))
                // A swatch with a 3 px gap ring in the panel color and an outer ring (1 px border, 2 px text when chosen).
                Box(
                    Modifier
                        .size(Dimens.swatch + if (chosen) 4.dp else 2.dp)
                        .clip(CircleShape)
                        .background(if (chosen) colors.text else colors.border)
                        .padding(if (chosen) 2.dp else 1.dp)
                        .clip(CircleShape)
                        .background(colors.bgElevated)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(colors.accent(name))
                        .clickable(role = Role.RadioButton) { onSelect(name) }
                        .semantics { contentDescription = label; selected = chosen },
                )
            }
        }
    }
}
