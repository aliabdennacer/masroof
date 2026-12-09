package app.masroof.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object C {
    val Ground = Color(0xFFF4F5F0)
    val Ink = Color(0xFF101312)
    val Lime = Color(0xFFD4F25A)
    val LimeSoft = Color(0xFFEEF8C9)
    val LimeInk = Color(0xFF4A5A0C)
    val Muted = Color(0xFF5B625E)
    val OnInkMuted = Color(0xFFB9BFBA)
    val Card = Color(0xFFFFFFFF)
    val Line = Color(0xFFE4E7DF)
    val Divider = Color(0xFFEEF0EA)
    val Track = Color(0xFF2A2F2C)
    val Warn = Color(0xFFB4440A)
    val WarnSoft = Color(0xFFFFF1E6)
    val WarnBright = Color(0xFFFFB27A)
    val Good = Color(0xFF3B7A0F)
}

private val scheme = lightColorScheme(
    primary = C.Ink,
    onPrimary = Color.White,
    secondary = C.Lime,
    onSecondary = C.Ink,
    background = C.Ground,
    onBackground = C.Ink,
    surface = C.Card,
    onSurface = C.Ink,
    surfaceVariant = C.Divider,
    onSurfaceVariant = C.Muted,
    outline = C.Line,
    error = C.Warn,
)

private val type = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun MasroofTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
