package app.ivory.chess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography

/** App chrome palette (everything except the board). */
@Immutable
data class IvoryColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundTop: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSunken: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val danger: Color,
    val success: Color,
    val glass: Color,
    val glassBorder: Color,
    val shadow: Color,
)

val ObsidianColors = IvoryColors(
    isDark = true,
    background = Color(0xFF0E1116),
    backgroundTop = Color(0xFF141922),
    surface = Color(0xFF161A21),
    surfaceRaised = Color(0xFF1D222B),
    surfaceSunken = Color(0xFF0A0C10),
    hairline = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFECE8E1),
    textSecondary = Color(0xFF9AA1AD),
    textTertiary = Color(0xFF5F6673),
    accent = Color(0xFFD9B77E),
    accentSoft = Color(0x33D9B77E),
    onAccent = Color(0xFF1A1408),
    danger = Color(0xFFE5484D),
    success = Color(0xFF6FCF97),
    glass = Color(0xCC161A21),
    glassBorder = Color(0x26FFFFFF),
    shadow = Color(0xFF000000),
)

val AlabasterColors = IvoryColors(
    isDark = false,
    background = Color(0xFFF3EFE7),
    backgroundTop = Color(0xFFF9F6F0),
    surface = Color(0xFFFBF9F4),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFE8E2D6),
    hairline = Color(0x1A1D1B18),
    textPrimary = Color(0xFF1D1B18),
    textSecondary = Color(0xFF6B665D),
    textTertiary = Color(0xFFA39D92),
    accent = Color(0xFF9C6B2E),
    accentSoft = Color(0x269C6B2E),
    onAccent = Color(0xFFFFF8EC),
    danger = Color(0xFFD13438),
    success = Color(0xFF2E8B57),
    glass = Color(0xD9FBF9F4),
    glassBorder = Color(0x33FFFFFF),
    shadow = Color(0xFF3A2E1C),
)

/** A board material. Squares get a subtle procedural grain; [frame] colours the bevelled border. */
@Immutable
data class BoardTheme(
    val id: String,
    val name: String,
    val light: Color,
    val dark: Color,
    val frame: Color,
    val frameEdge: Color,
    val grain: Float,
    val lastMove: Color,
    val selection: Color,
    val hint: Color,
    val coordinateOnLight: Color,
    val coordinateOnDark: Color,
)

object BoardThemes {
    val Ivory = BoardTheme(
        id = "ivory", name = "Ivory & Slate",
        light = Color(0xFFE9E3D5), dark = Color(0xFF7F8A9A),
        frame = Color(0xFF1B2029), frameEdge = Color(0xFF2B323E), grain = 0.035f,
        lastMove = Color(0x66E2B866), selection = Color(0x80E7C27A), hint = Color(0x38141A22),
        coordinateOnLight = Color(0xFF7F8A9A), coordinateOnDark = Color(0xFFE9E3D5),
    )
    val Walnut = BoardTheme(
        id = "walnut", name = "Walnut",
        light = Color(0xFFEAD7B7), dark = Color(0xFFA77A55),
        frame = Color(0xFF3A2618), frameEdge = Color(0xFF5A3D27), grain = 0.07f,
        lastMove = Color(0x70F2CF6B), selection = Color(0x88F6D27E), hint = Color(0x402A1A0E),
        coordinateOnLight = Color(0xFFA77A55), coordinateOnDark = Color(0xFFEAD7B7),
    )
    val Sage = BoardTheme(
        id = "sage", name = "Sage",
        light = Color(0xFFE7E9DA), dark = Color(0xFF889A7A),
        frame = Color(0xFF1E261C), frameEdge = Color(0xFF34402F), grain = 0.04f,
        lastMove = Color(0x66E9D36A), selection = Color(0x80F0DC7A), hint = Color(0x3A1A2416),
        coordinateOnLight = Color(0xFF889A7A), coordinateOnDark = Color(0xFFE7E9DA),
    )
    val Marble = BoardTheme(
        id = "marble", name = "Graphite Marble",
        light = Color(0xFFCDD0D6), dark = Color(0xFF5A606B),
        frame = Color(0xFF15171B), frameEdge = Color(0xFF2A2E35), grain = 0.05f,
        lastMove = Color(0x6696B7E8), selection = Color(0x80A9C6F0), hint = Color(0x40101318),
        coordinateOnLight = Color(0xFF5A606B), coordinateOnDark = Color(0xFFCDD0D6),
    )

    val all = listOf(Ivory, Walnut, Sage, Marble)

    fun byId(id: String?): BoardTheme = all.firstOrNull { it.id == id } ?: Ivory
}

val LocalIvoryColors = staticCompositionLocalOf { ObsidianColors }

/** False when the system "remove animations" setting is on: decorative entrances are skipped. */
val LocalMotionEnabled = staticCompositionLocalOf { true }

/** Mirrors the user's haptics setting for UI-level touch feedback. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

/**
 * Display and headline sizes are set in a serif, the voice of a printed chess book; everything
 * you read or tap while playing stays in the sans. Numbers use tabular figures where they change.
 */
private val IvoryTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.6.sp),
)

@Composable
fun IvoryTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) ObsidianColors else AlabasterColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.background, onBackground = colors.textPrimary,
            surface = colors.surface, onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceRaised, onSurfaceVariant = colors.textSecondary,
            outline = colors.hairline, error = colors.danger,
            surfaceContainerLow = colors.surface, surfaceContainer = colors.surfaceRaised,
            surfaceContainerHigh = colors.surfaceRaised,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.background, onBackground = colors.textPrimary,
            surface = colors.surface, onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceSunken, onSurfaceVariant = colors.textSecondary,
            outline = colors.hairline, error = colors.danger,
            surfaceContainerLow = colors.surface, surfaceContainer = colors.surfaceRaised,
            surfaceContainerHigh = colors.surfaceRaised,
        )
    }
    CompositionLocalProvider(LocalIvoryColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = IvoryTypography, content = content)
    }
}

object Ivory {
    val colors: IvoryColors
        @Composable get() = LocalIvoryColors.current
}
