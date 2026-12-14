package com.tfassbender.bucketlist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tfassbender.bucketlist.domain.ListStyle
import com.tfassbender.bucketlist.domain.Theme

/**
 * The design tokens of the web app (frontend/src/styles/tokens.css): the dark theme from the mockups and
 * the light theme. Components use these instead of Material's color roles.
 */
@Immutable
data class AppColors(
    val bg: Color,
    val bgElevated: Color,
    val bgElevated2: Color,
    val border: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val onAccent: Color,
    val backdrop: Color,
    val coral: Color,
    val amber: Color,
    val mint: Color,
    val sky: Color,
    val violet: Color,
    val pink: Color,
    val lime: Color,
    val isDark: Boolean,
) {
    /** Photo overlays stay dark in both themes. */
    val overlay = Color(0xF005060F)
    val overlayControl = Color(0xA6000000)
    val overlayText = Color(0xFFF2F3FF)

    /** An accent color by name (`sky`, `coral`, …); unknown names fall back to sky (lib/listStyle.ts, colorVar). */
    fun accent(name: String): Color = when (ListStyle.knownColor(name)) {
        "coral" -> coral
        "amber" -> amber
        "mint" -> mint
        "violet" -> violet
        "pink" -> pink
        "lime" -> lime
        else -> sky
    }
}

val DarkColors = AppColors(
    bg = Color(0xFF0F1020),
    bgElevated = Color(0xFF181A2E),
    bgElevated2 = Color(0xFF212440),
    border = Color(0xFF2C3054),
    text = Color(0xFFF2F3FF),
    textMuted = Color(0xFF9A9CC4),
    textFaint = Color(0xFF6B6E99),
    onAccent = Color(0xFF0F1020),
    backdrop = Color(0x9905060F),
    coral = Color(0xFFFF6B6B),
    amber = Color(0xFFFFC94D),
    mint = Color(0xFF3EE0B0),
    sky = Color(0xFF4CC9F0),
    violet = Color(0xFFA78BFA),
    pink = Color(0xFFF472B6),
    lime = Color(0xFFA3E635),
    isDark = true,
)

val LightColors = AppColors(
    bg = Color(0xFFF6F6FB),
    bgElevated = Color(0xFFFFFFFF),
    bgElevated2 = Color(0xFFECECF6),
    border = Color(0xFFD9D9EA),
    text = Color(0xFF1A1B2E),
    textMuted = Color(0xFF55587A),
    textFaint = Color(0xFF8A8CAB),
    onAccent = Color(0xFF1A1B2E),
    backdrop = Color(0x59141428),
    coral = Color(0xFFE5484D),
    amber = Color(0xFFD99A00),
    mint = Color(0xFF12A37A),
    sky = Color(0xFF0E8FC2),
    violet = Color(0xFF7C5CE6),
    pink = Color(0xFFD6408F),
    lime = Color(0xFF5F9E0A),
    isDark = false,
)

/** Spacing, sizes and radii of tokens.css (1 CSS px = 1 dp). */
object Dimens {
    val space1 = 4.dp
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space5 = 24.dp
    val space6 = 32.dp

    val line = 1.dp
    val lineThick = 2.dp
    val progress = 8.dp
    val progressThin = 3.dp
    val avatarSm = 26.dp
    val avatar = 36.dp
    val touch = 40.dp
    val iconTile = 44.dp
    val iconTileLg = 56.dp
    val check = 28.dp
    val swatch = 32.dp

    val radiusSm = 8.dp
    val radiusMd = 14.dp
    val radiusLg = 20.dp
}

/** Font sizes of tokens.css (1rem = 16 px). */
object FontSizes {
    val xs = 12.sp
    val sm = 13.sp
    val md = 15.sp
    val lg = 18.sp
    val xl = 26.sp
    val xxl = 32.sp
}

private val LocalAppColors = staticCompositionLocalOf { DarkColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

fun isDarkTheme(preference: Theme, systemDark: Boolean): Boolean =
    preference == Theme.DARK || (preference == Theme.SYSTEM && systemDark)

@Composable
fun BucketListTheme(preference: Theme, content: @Composable () -> Unit) {
    val colors = if (isDarkTheme(preference, isSystemInDarkTheme())) DarkColors else LightColors
    val base = TextStyle(fontSize = FontSizes.md, lineHeight = 22.sp, color = colors.text)
    val typography = Typography(bodyLarge = base, bodyMedium = base, bodySmall = base.copy(fontSize = FontSizes.sm, lineHeight = 18.sp))
    val scheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.violet, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
            surface = colors.bgElevated, onSurface = colors.text, surfaceVariant = colors.bgElevated2,
            onSurfaceVariant = colors.textMuted, surfaceContainerHigh = colors.bgElevated, surfaceContainerHighest = colors.bgElevated2,
            surfaceContainerLow = colors.bgElevated, surfaceContainer = colors.bgElevated,
            outline = colors.border, outlineVariant = colors.border, error = colors.coral,
            secondaryContainer = colors.violet, onSecondaryContainer = colors.onAccent,
        )
    } else {
        lightColorScheme(
            primary = colors.violet, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
            surface = colors.bgElevated, onSurface = colors.text, surfaceVariant = colors.bgElevated2,
            onSurfaceVariant = colors.textMuted, surfaceContainerHigh = colors.bgElevated, surfaceContainerHighest = colors.bgElevated2,
            surfaceContainerLow = colors.bgElevated, surfaceContainer = colors.bgElevated,
            outline = colors.border, outlineVariant = colors.border, error = colors.coral,
            secondaryContainer = colors.violet, onSecondaryContainer = colors.onAccent,
        )
    }
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
