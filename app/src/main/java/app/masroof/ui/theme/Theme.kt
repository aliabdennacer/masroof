package app.masroof.ui.theme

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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** One accent the user can pick: the colour, a soft tint of it, and a dark ink for text on the tint. */
@Immutable
data class Accent(val id: String, val color: Color, val soft: Color, val ink: Color)

val Accents = listOf(
    Accent("lime", Color(0xFFD4F25A), Color(0xFFEEF8C9), Color(0xFF4A5A0C)),
    Accent("sky", Color(0xFF8FD3FF), Color(0xFFDDF1FF), Color(0xFF0F4C75)),
    Accent("mint", Color(0xFF7EE2B8), Color(0xFFDDF7EC), Color(0xFF0E5A3C)),
    Accent("coral", Color(0xFFFFB199), Color(0xFFFFE6DE), Color(0xFF8A2F12)),
    Accent("lavender", Color(0xFFC9B6FF), Color(0xFFEEE8FF), Color(0xFF4B2A9E)),
    Accent("sand", Color(0xFFF2D27A), Color(0xFFFBF1D2), Color(0xFF6B5200)),
)

@Immutable
data class Palette(
    val ground: Color,
    val ink: Color,
    val strong: Color,
    val onStrong: Color,
    val onStrongMuted: Color,
    val card: Color,
    val line: Color,
    val divider: Color,
    val muted: Color,
    val track: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val warn: Color,
    val warnSoft: Color,
    val warnBright: Color,
    val good: Color,
    val dark: Boolean,
)

private fun lightPalette(a: Accent) = Palette(
    ground = Color(0xFFF4F5F0), ink = Color(0xFF101312), strong = Color(0xFF101312), onStrong = Color.White,
    onStrongMuted = Color(0xFFB9BFBA), card = Color.White, line = Color(0xFFE4E7DF), divider = Color(0xFFEEF0EA),
    muted = Color(0xFF5B625E), track = Color(0xFF2A2F2C), accent = a.color, accentSoft = a.soft, accentInk = a.ink,
    warn = Color(0xFFB4440A), warnSoft = Color(0xFFFFF1E6), warnBright = Color(0xFFFFB27A), good = Color(0xFF3B7A0F), dark = false,
)

private fun darkPalette(a: Accent) = Palette(
    ground = Color(0xFF0E1110), ink = Color(0xFFF1F3EE), strong = Color(0xFF242A27), onStrong = Color.White,
    onStrongMuted = Color(0xFFA9B0AB), card = Color(0xFF171B19), line = Color(0xFF2A302D), divider = Color(0xFF222725),
    muted = Color(0xFF9AA29C), track = Color(0xFF353C38), accent = a.color,
    accentSoft = a.color.copy(alpha = 0.18f).compositeOver(Color(0xFF171B19)), accentInk = a.color,
    warn = Color(0xFFFF9A62), warnSoft = Color(0xFF3A2116), warnBright = Color(0xFFFFB27A), good = Color(0xFF9BDB6B), dark = true,
)

val LocalPalette = staticCompositionLocalOf { lightPalette(Accents.first()) }

/** Colour tokens. Read through the palette so dark mode and accents apply everywhere. */
object C {
    val Ground: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ground
    /** Main text colour. */
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
    /** Solid dark surfaces: the hero card, selected chips, main buttons. */
    val Strong: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.strong
    val OnStrong: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onStrong
    val OnInkMuted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onStrongMuted
    val Card: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.card
    val Line: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.line
    val Divider: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.divider
    val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
    val Track: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.track
    /** The user's accent colour (lime by default). */
    val Lime: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
    val LimeSoft: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accentSoft
    val LimeInk: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accentInk
    /** Text on top of the accent colour; accents are all light, so this stays dark. */
    val OnAccent: Color = Color(0xFF101312)
    val Warn: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.warn
    val WarnSoft: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.warnSoft
    val WarnBright: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.warnBright
    val Good: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.good
    /** Main buttons: ink in light mode, the accent in dark mode so they stand out. */
    val Primary: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.let { if (it.dark) it.accent else it.strong }
    val OnPrimary: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.let { if (it.dark) OnAccent else Color.White }
    val SwitchTrack: Color @Composable @ReadOnlyComposable get() = Primary
    val SwitchThumb: Color @Composable @ReadOnlyComposable get() = OnPrimary
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) = androidx.compose.ui.text.font.Font(
    res, FontWeight(w), variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w))
)

/** Inter for text, as in the design. */
val Inter = androidx.compose.ui.text.font.FontFamily(
    variable(app.masroof.R.font.inter, 400), variable(app.masroof.R.font.inter, 500),
    variable(app.masroof.R.font.inter, 600), variable(app.masroof.R.font.inter, 700),
)

/** Space Grotesk for headings and big numbers. */
val Grotesk = androidx.compose.ui.text.font.FontFamily(
    variable(app.masroof.R.font.space_grotesk, 500), variable(app.masroof.R.font.space_grotesk, 600), variable(app.masroof.R.font.space_grotesk, 700),
)

/** IBM Plex Sans Arabic for everything in Arabic. */
val PlexArabic = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(app.masroof.R.font.plex_arabic_regular, FontWeight.Normal),
    androidx.compose.ui.text.font.Font(app.masroof.R.font.plex_arabic_medium, FontWeight.Medium),
    androidx.compose.ui.text.font.Font(app.masroof.R.font.plex_arabic_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(app.masroof.R.font.plex_arabic_bold, FontWeight.Bold),
)

/** Font for headings and large figures in the current language. */
val LocalDisplayFont = staticCompositionLocalOf { Grotesk }

/** Display font for headings and amounts. */
object Fonts {
    val Display: androidx.compose.ui.text.font.FontFamily @Composable @ReadOnlyComposable get() = LocalDisplayFont.current
}

private fun typeFor(body: androidx.compose.ui.text.font.FontFamily, display: androidx.compose.ui.text.font.FontFamily) = Typography(
    headlineLarge = TextStyle(fontFamily = display, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = display, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = body, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = body, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = body, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = body, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = body, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = body, fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

/** [themeMode]: 0 = follow the phone, 1 = light, 2 = dark. */
@Composable
fun MasroofTheme(themeMode: Int = 0, accentId: String = "lime", content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val accent = Accents.firstOrNull { it.id == accentId } ?: Accents.first()
    val p = if (dark) darkPalette(accent) else lightPalette(accent)
    val scheme = if (dark) darkColorScheme(
        primary = p.ink, onPrimary = p.ground, secondary = p.accent, onSecondary = C.OnAccent,
        background = p.ground, onBackground = p.ink, surface = p.card, onSurface = p.ink,
        surfaceVariant = p.divider, onSurfaceVariant = p.muted, outline = p.line, error = p.warn,
        surfaceContainerHigh = p.card, surfaceContainer = p.card,
    ) else lightColorScheme(
        primary = p.ink, onPrimary = Color.White, secondary = p.accent, onSecondary = C.OnAccent,
        background = p.ground, onBackground = p.ink, surface = p.card, onSurface = p.ink,
        surfaceVariant = p.divider, onSurfaceVariant = p.muted, outline = p.line, error = p.warn,
    )
    val arabic = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ar"
    val body = if (arabic) PlexArabic else Inter
    val display = if (arabic) PlexArabic else Grotesk
    CompositionLocalProvider(LocalPalette provides p, LocalDisplayFont provides display) {
        MaterialTheme(colorScheme = scheme, typography = typeFor(body, display)) {
            // Plain Text() picks up the body font too.
            CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides TextStyle(fontFamily = body), content = content)
        }
    }
}
