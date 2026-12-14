package com.tfassbender.bucketlist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ApiError
import com.tfassbender.bucketlist.data.remote.Member
import com.tfassbender.bucketlist.domain.Format
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.domain.initial
import com.tfassbender.bucketlist.sync.Changes
import com.tfassbender.bucketlist.sync.SaveStatus
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes

/** The translated text of an error code (`error_<CODE>`, falling back to error_UNKNOWN); ErrorMessage.tsx. */
@Composable
@ReadOnlyComposable
fun errorText(error: ApiError): String = stringResource(ERROR_STRINGS[error.code] ?: R.string.error_UNKNOWN)

/** A coral box with the error's text; nothing for null. */
@Composable
fun ErrorMessage(error: ApiError?, modifier: Modifier = Modifier) {
    if (error == null) return
    ErrorBox(errorText(error), modifier)
}

@Composable
fun ErrorBox(text: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Text(
        text,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(colors.coral.copy(alpha = 0.14f))
            .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
        color = colors.coral,
        fontSize = FontSizes.sm,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Thick rounded bar; the default fill is the mint-sky-violet gradient (ProgressBar.module.css). */
@Composable
fun ProgressBar(done: Int, total: Int, modifier: Modifier = Modifier, fill: Color? = null) {
    val colors = AppTheme.colors
    val fraction = Format.percent(done, total) / 100f
    Box(
        modifier
            .height(Dimens.progress)
            .clip(CircleShape)
            .background(colors.bgElevated2),
    ) {
        if (fraction > 0f) {
            val brush = if (fill != null) Brush.linearGradient(listOf(fill, fill)) else Brush.horizontalGradient(listOf(colors.mint, colors.sky, colors.violet))
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(CircleShape).background(brush))
        }
    }
}

/** A round avatar with the name's initial in the person's stable color (Avatar.tsx). */
@Composable
fun Avatar(userId: String, name: String, modifier: Modifier = Modifier, size: Dp = Dimens.avatar, ringColor: Color = AppTheme.colors.bg) {
    val colors = AppTheme.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.accent(ListStyle.personColor(userId)))
            .border(Dimens.lineThick, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial(name), color = colors.onAccent, fontWeight = FontWeight.Bold, fontSize = if (size < Dimens.avatar) FontSizes.xs else FontSizes.sm)
    }
}

/** Up to three small avatars, then "+n". */
@Composable
fun AvatarStack(members: List<Member>, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val shown = members.take(if (members.size > 3) 2 else 3)
    val hidden = members.size - shown.size
    Row(modifier) {
        shown.forEachIndexed { index, member ->
            Avatar(member.userId, member.displayName, Modifier.offset(x = (-8).dp * index), size = Dimens.avatarSm, ringColor = colors.bgElevated)
        }
        if (hidden > 0) {
            Box(
                Modifier
                    .offset(x = (-8).dp * shown.size)
                    .size(Dimens.avatarSm)
                    .clip(CircleShape)
                    .background(colors.bgElevated2)
                    .border(Dimens.lineThick, colors.bgElevated, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("+$hidden", color = colors.textMuted, fontSize = FontSizes.xs, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Renders `<b>…</b>` (kept literal by scripts/sync_strings.py) bold in [boldColor], like the web's <Trans>. */
fun richText(text: String, boldColor: Color): AnnotatedString = buildAnnotatedString {
    var rest = text
    while (true) {
        val start = rest.indexOf("<b>")
        val end = rest.indexOf("</b>")
        if (start < 0 || end < start) {
            append(rest)
            break
        }
        append(rest.substring(0, start))
        withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Bold)) { append(rest.substring(start + 3, end)) }
        rest = rest.substring(end + 4)
    }
}

/** The amber edit-mode banner, with the autosave state on its right (.editBanner + SaveStatus). */
@Composable
fun EditBanner(text: String, modifier: Modifier = Modifier, status: SaveStatus? = null) {
    val colors = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.space4)
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(colors.amber.copy(alpha = 0.14f))
            .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FaIcon(R.drawable.fa_pen, size = 12.dp, tint = colors.amber)
        Text(text, Modifier.weight(1f), color = colors.amber, fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold)
        val label = when (status) {
            SaveStatus.PENDING, SaveStatus.SAVING -> stringResource(R.string.common_saving)
            SaveStatus.SAVED -> stringResource(R.string.common_saved)
            else -> null
        }
        if (label != null) Text(label, color = colors.textMuted, fontSize = FontSizes.sm, maxLines = 1)
    }
}

enum class ChangeSubject { LIST, ITEM }

/** "Eva hat diese Liste inzwischen geändert." (doc/sync.md, "Changed-meanwhile banner"); ChangedBanner.tsx. */
@Composable
fun ChangedBanner(changes: Changes, people: Map<String, String>, subject: ChangeSubject, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val someone = stringResource(R.string.common_someone)
    val names = changes.authors.map { people[it] ?: someone }
    val message = if (names.isNotEmpty()) {
        val joined = joinNames(names, stringResource(R.string.app_and))
        val plural = if (subject == ChangeSubject.LIST) R.plurals.sync_changedBy_list else R.plurals.sync_changedBy_item
        pluralStringResource(plural, names.size, joined)
    } else {
        stringResource(if (subject == ChangeSubject.LIST) R.string.sync_changed_list else R.string.sync_changed_item)
    }
    val dismissLabel = stringResource(R.string.sync_dismiss)
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.space4)
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(colors.sky.copy(alpha = 0.14f))
            .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
    ) {
        FaIcon(R.drawable.fa_arrows_rotate, size = 13.dp, tint = colors.sky)
        Text(message, Modifier.weight(1f), color = colors.sky, fontSize = FontSizes.sm, fontWeight = FontWeight.SemiBold)
        Box(
            Modifier
                .size(Dimens.check)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss)
                .semantics { contentDescription = dismissLabel },
            contentAlignment = Alignment.Center,
        ) { FaIcon(R.drawable.fa_xmark, size = 13.dp, tint = colors.sky) }
    }
}

/** "Eva", "Eva und Tom", "Eva, Tom und Lea" (Intl.ListFormat, type conjunction). */
fun joinNames(names: List<String>, and: String): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " $and " + names.last()
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppTheme.colors.violet)
    }
}

/** Shown when a page's data is gone (deleted meanwhile, or the user left the space), with the way back. */
@Composable
fun NotFoundNotice(error: ApiError, onBack: () -> Unit) {
    Page {
        Panel {
            ErrorMessage(error)
            AppButton(stringResource(R.string.common_back), onBack)
        }
    }
}

/** The current UI locale (for dates and sorting). */
@Composable
@ReadOnlyComposable
fun currentLocale(): java.util.Locale = LocalConfiguration.current.locales[0]
