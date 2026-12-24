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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import app.ivory.chess.R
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
    textSecondary = Color(0xFFAAB0BB),
    // The quietest text still reads at 4.5:1 on every surface.
    textTertiary = Color(0xFF838B99),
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
    textSecondary = Color(0xFF57524A),
    textTertiary = Color(0xFF726C61),
    accent = Color(0xFF9C6B2E),
    accentSoft = Color(0x269C6B2E),
    onAccent = Color(0xFFFFF8EC),
    danger = Color(0xFFD13438),
    success = Color(0xFF2E8B57),
    glass = Color(0xD9FBF9F4),
    glassBorder = Color(0x33FFFFFF),
    shadow = Color(0xFF3A2E1C),
)

/** What a board is made of: decides the surface detail of its squares (and, for wood, its frame). */
enum class SurfaceMaterial { WOOD, STONE, MARBLE, LINEN }

/** A board: square colours, the [material] they are cut from, and the bevelled [frame]. */
@Immutable
data class BoardTheme(
    val id: String,
    val name: String,
    val light: Color,
    val dark: Color,
    val frame: Color,
    val frameEdge: Color,
    val material: SurfaceMaterial,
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
        frame = Color(0xFF1B2029), frameEdge = Color(0xFF2B323E), material = SurfaceMaterial.STONE,
        lastMove = Color(0x66E2B866), selection = Color(0x80E7C27A), hint = Color(0x38141A22),
        coordinateOnLight = Color(0xFF7F8A9A), coordinateOnDark = Color(0xFFE9E3D5),
    )
    val Walnut = BoardTheme(
        id = "walnut", name = "Walnut",
        light = Color(0xFFF1DEBC), dark = Color(0xFFAE7F58),
        frame = Color(0xFF3A2618), frameEdge = Color(0xFF5A3D27), material = SurfaceMaterial.WOOD,
        lastMove = Color(0x70F2CF6B), selection = Color(0x88F6D27E), hint = Color(0x402A1A0E),
        coordinateOnLight = Color(0xFFA77A55), coordinateOnDark = Color(0xFFEAD7B7),
    )
    val Sage = BoardTheme(
        id = "sage", name = "Sage",
        light = Color(0xFFE7E9DA), dark = Color(0xFF889A7A),
        frame = Color(0xFF1E261C), frameEdge = Color(0xFF34402F), material = SurfaceMaterial.LINEN,
        lastMove = Color(0x66E9D36A), selection = Color(0x80F0DC7A), hint = Color(0x3A1A2416),
        coordinateOnLight = Color(0xFF889A7A), coordinateOnDark = Color(0xFFE7E9DA),
    )
    val Marble = BoardTheme(
        id = "marble", name = "Graphite Marble",
        light = Color(0xFFCDD0D6), dark = Color(0xFF5A606B),
        frame = Color(0xFF15171B), frameEdge = Color(0xFF2A2E35), material = SurfaceMaterial.MARBLE,
        lastMove = Color(0x6696B7E8), selection = Color(0x80A9C6F0), hint = Color(0x40101318),
        coordinateOnLight = Color(0xFF5A606B), coordinateOnDark = Color(0xFFCDD0D6),
    )

    val Mahogany = BoardTheme(
        id = "mahogany", name = "Mahogany",
        light = Color(0xFFEBCDA6), dark = Color(0xFF94523A),
        frame = Color(0xFF2B140D), frameEdge = Color(0xFF4A271B), material = SurfaceMaterial.WOOD,
        lastMove = Color(0x70F0C860), selection = Color(0x88F5D07A), hint = Color(0x402A120A),
        coordinateOnLight = Color(0xFF94523A), coordinateOnDark = Color(0xFFEBCDA6),
    )
    val Travertine = BoardTheme(
        id = "travertine", name = "Travertine",
        light = Color(0xFFEDE3D2), dark = Color(0xFFA8917A),
        frame = Color(0xFF2A241E), frameEdge = Color(0xFF433A31), material = SurfaceMaterial.MARBLE,
        lastMove = Color(0x66E7C064), selection = Color(0x80EFCF80), hint = Color(0x3A241B12),
        coordinateOnLight = Color(0xFFA8917A), coordinateOnDark = Color(0xFFEDE3D2),
    )

    val all = listOf(Ivory, Walnut, Marble, Sage, Mahogany, Travertine)

    fun byId(id: String?): BoardTheme = all.firstOrNull { it.id == id } ?: Ivory
}

val LocalIvoryColors = staticCompositionLocalOf { ObsidianColors }

/** False when the system "remove animations" setting is on: decorative entrances are skipped. */
val LocalMotionEnabled = staticCompositionLocalOf { true }

/** The player's piece pace: a multiplier on flight times (see PieceMotion). */
val LocalPiecePace = staticCompositionLocalOf { 1f }

/** Mirrors the user's haptics setting for UI-level touch feedback. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

/**
 * The two voices of the brand.
 *
 * Cormorant Garamond, a Garamond cut for display sizes, sets titles and moments: the face of a
 * well-printed chess book. Inter sets everything you read or tap while playing: it stays crisp at
 * small sizes and has true tabular figures for clocks, scores and move numbers. Both are bundled
 * (SIL Open Font License; the licences ship in assets/licenses).
 */
object IvoryFonts {
    val Display = FontFamily(
        Font(R.font.cormorant_medium, FontWeight.Medium),
        Font(R.font.cormorant_semibold, FontWeight.SemiBold),
        Font(R.font.cormorant_bold, FontWeight.Bold),
        Font(R.font.cormorant_medium_italic, FontWeight.Medium, FontStyle.Italic),
        Font(R.font.cormorant_semibold_italic, FontWeight.SemiBold, FontStyle.Italic),
    )
    val Text = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )
}

/** Cormorant's own digits rise and dip like lowercase letters; these stand level, as a rating should. */
private const val LINING = "lnum"

/**
 * Display sizes run large because Cormorant's x-height is small; Inter is tightened slightly as it
 * grows and opened up for small capitals.
 */
private val IvoryTypography = Typography(
    displayLarge = TextStyle(fontFamily = IvoryFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 54.sp, lineHeight = 56.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = LINING),
    displayMedium = TextStyle(fontFamily = IvoryFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = LINING),
    displaySmall = TextStyle(fontFamily = IvoryFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = LINING),
    headlineMedium = TextStyle(fontFamily = IvoryFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp, fontFeatureSettings = LINING),
    headlineSmall = TextStyle(fontFamily = IvoryFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 27.sp, lineHeight = 31.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = LINING),
    titleLarge = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp),
    titleSmall = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    bodyMedium = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = (-0.05).sp),
    bodySmall = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.1.sp),
    labelSmall = TextStyle(fontFamily = IvoryFonts.Text, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.9.sp),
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
