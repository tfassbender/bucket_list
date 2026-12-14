package com.tfassbender.bucketlist.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes

/** The page background of global.css: two soft radial glows (violet top right, pink left) over --bg. */
@Composable
fun PageBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                val violet = colors.violet.copy(alpha = 0.22f)
                val pink = colors.pink.copy(alpha = 0.14f)
                drawRect(Brush.radialGradient(listOf(violet, Color.Transparent), center = Offset(size.width, -size.height * 0.03f), radius = 600.dp.toPx() * 0.75f))
                drawRect(Brush.radialGradient(listOf(pink, Color.Transparent), center = Offset(-size.width * 0.1f, size.height * 0.2f), radius = 500.dp.toPx() * 0.6f))
            },
        content = content,
    )
}

/** A page: scrollable single column, 16 dp padding, clear of the system bars and the keyboard (ui.module.css .page). */
@Composable
fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            // Bars outside the scroll: content scrolls below the status bar instead of under it.
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = Dimens.space4, end = Dimens.space4, top = Dimens.space4, bottom = Dimens.space6),
        content = content,
    )
}

@Composable
fun TopBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(bottom = Dimens.space4),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Round 40 dp button with a border (.iconButton). */
@Composable
fun CircleIconButton(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Box(
        modifier
            .size(Dimens.touch)
            .clip(CircleShape)
            .background(colors.bgElevated)
            .border(Dimens.line, colors.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        FaIcon(icon, tint = colors.text)
    }
}

/** The amber "✓ Fertig" pill that ends edit mode (.doneButton). */
@Composable
fun DoneButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier
            .heightIn(min = Dimens.touch)
            .clip(CircleShape)
            .background(colors.amber)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FaIcon(R.drawable.fa_check, tint = colors.onAccent)
        Text(androidx.compose.ui.res.stringResource(R.string.common_done), color = colors.onAccent, fontWeight = FontWeight.Bold)
    }
}

enum class ButtonKind { DEFAULT, PRIMARY, DANGER }

/** The pill buttons of ui.module.css: .button, .primary (violet-to-pink gradient) and .danger (coral outline). */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.DEFAULT,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    val shape = CircleShape
    val content = when (kind) {
        ButtonKind.PRIMARY -> colors.onAccent
        ButtonKind.DANGER -> colors.coral
        ButtonKind.DEFAULT -> colors.text
    }
    val background: Modifier = when (kind) {
        ButtonKind.PRIMARY -> Modifier.background(Brush.linearGradient(listOf(colors.violet, colors.pink)), shape)
        ButtonKind.DANGER -> Modifier.border(Dimens.line, lerpColor(colors.coral, colors.border, 0.55f), shape)
        ButtonKind.DEFAULT -> Modifier.background(colors.bgElevated, shape).border(Dimens.line, colors.border, shape)
    }
    Row(
        modifier
            .heightIn(min = Dimens.touch)
            .alpha(if (enabled) 1f else 0.6f)
            .then(background)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.space4, vertical = Dimens.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2, Alignment.CenterHorizontally),
    ) {
        if (icon != null) FaIcon(icon, tint = content)
        Text(text, color = content, fontWeight = if (kind == ButtonKind.PRIMARY) FontWeight.Bold else FontWeight.SemiBold)
    }
}

/** Underlined sky-colored text button (.linkButton) and links on the auth pages. */
@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, fontSize: TextUnit = FontSizes.md, color: Color = AppTheme.colors.sky) {
    Text(
        text,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        color = color,
        fontWeight = FontWeight.SemiBold,
        fontSize = fontSize,
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
    )
}

/** A card (.panel): elevated background, border, 14 dp corners, 16 dp padding and gap. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    gap: Dp = Dimens.space4,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Dimens.radiusMd)
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.bgElevated, shape)
            .border(Dimens.line, colors.border, shape)
            .padding(Dimens.space4),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

/** Small uppercase label above a field or section (.fieldLabel / .sectionTitle). */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        fontSize = FontSizes.xs,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.08.em,
        color = AppTheme.colors.textMuted,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    FieldLabel(text, modifier.padding(bottom = Dimens.space2))
}

@Composable
fun MutedText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = AppTheme.colors.textMuted, fontSize = FontSizes.sm)
}

/** A labelled text input (.field + .input). */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
    maxLength: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    placeholder: String? = null,
    textStyle: TextStyle = TextStyle(),
    testTag: String? = null,
    accent: Color? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
        FieldLabel(label)
        AppInput(value, onValueChange, Modifier.fillMaxWidth(), singleLine, password, maxLength, keyboardOptions, keyboardActions, placeholder, textStyle, label, testTag, accent)
    }
}

@Composable
fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
    maxLength: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    placeholder: String? = null,
    textStyle: TextStyle = TextStyle(),
    contentDescription: String? = null,
    testTag: String? = null,
    accent: Color? = null,
) {
    val colors = AppTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Dimens.radiusSm)
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(if (maxLength != null) it.take(maxLength) else it) },
        modifier = modifier
            .heightIn(min = if (singleLine) Dimens.touch else Dimens.space6 * 3)
            .background(colors.bg, shape)
            .border(Dimens.line, if (focused) accent ?: colors.violet else colors.border, shape)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        singleLine = singleLine,
        textStyle = TextStyle(color = colors.text, fontSize = FontSizes.md).merge(textStyle),
        cursorBrush = SolidColor(accent ?: colors.violet),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interaction,
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = Dimens.space3, vertical = Dimens.space2), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty() && placeholder != null) Text(placeholder, color = colors.textFaint, style = TextStyle(fontSize = FontSizes.md).merge(textStyle))
                inner()
            }
        },
    )
}

/** A colored tag pill (.tag). */
@Composable
fun TagChip(text: String, color: Color, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = Dimens.space2, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space1),
    ) {
        Text(text, color = color, fontSize = FontSizes.xs, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) CompositionLocalProvider(LocalContentColor provides color) { trailing() }
    }
}

/** The thin rule with a label used for "Erledigt (n)" and "Listendetails bearbeiten" (.doneToggle). */
@Composable
fun SectionToggle(text: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(vertical = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FaIcon(if (expanded) R.drawable.fa_chevron_down else R.drawable.fa_chevron_right, size = 12.dp, tint = colors.textMuted)
        Text(text.uppercase(), color = colors.textMuted, fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold, letterSpacing = 0.08.em)
        Box(Modifier.weight(1f).height(Dimens.line).background(colors.border))
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.size(width = 0.dp, height = height))

/** Content width cap for tablets (ui.module.css: --size-page 720px). */
fun Modifier.pageWidth(): Modifier = this.widthIn(max = 720.dp)

fun lerpColor(a: Color, b: Color, fraction: Float): Color = androidx.compose.ui.graphics.lerp(a, b, fraction)

