package app.pfanne.tv.ui

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pfanne.tv.R

/** Pfanne's colours, as in Spiegelei: a black pan, egg white for text and focus, yolk for what is chosen. */
object Palette {
    val Background = Color(0xFF0C0C0E)
    val Label = Color(0xFFF7F5F0)
    val SecondaryLabel = Color(0xFFB9B7B1)
    val TertiaryLabel = Color(0xFFA9A7A1)
    /** A card or menu. Opaque on purpose: blending over live video costs a TV chip time. */
    val Panel = Color(0xFF1C1C20)
    val Glass = Color(0xFF18181C)
    val Tile = Color(0xFF26262B)
    val Fill = Color(0xFF2A2A2F)
    val FillStrong = Color(0xFF3A3A41)
    val Hairline = Color(0xFF2C2C31)
    val Green = Color(0xFF34A853)
    val Orange = Color(0xFFF29A0C)
    val Red = Color(0xFFFFB4AC)
    val RedFill = Color(0xFF45201F)
    val Yolk = Color(0xFFFFB81F)
    val OnYolk = Color(0xFF1A1204)

    /** The focused control: a white plate with dark content, readable from the sofa. */
    val Focus = Color(0xFFFFFFFF)
    val OnFocus = Color(0xFF111113)
}

object Motion {
    /** Strong ease-out: entrances, anything that answers the user. */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** On-screen movement between two resting places. */
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    /** iOS sheet curve, for panels sliding in. */
    val Drawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
}

/** True when the TV's animator scale is 0 ("remove animations"). Motion collapses to fades. */
val LocalReducedMotion = staticCompositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
private fun inter(opticalSize: Float) = if (Build.VERSION.SDK_INT < 26) FontFamily.SansSerif else FontFamily(
    (1..9).map { i ->
        val w = i * 100
        Font(
            R.font.inter,
            FontWeight(w),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

val InterText = inter(14f)
val InterDisplay = inter(32f)

object Type {
    val LargeTitle = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W600,
        fontSize = 26.sp, letterSpacing = (-0.015).em, color = Palette.Label,
    )
    val Title = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W600,
        fontSize = 19.sp, letterSpacing = (-0.01).em, color = Palette.Label,
    )
    val Headline = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W600,
        fontSize = 15.sp, letterSpacing = (-0.005).em, color = Palette.Label,
    )
    val Body = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 14.sp, color = Palette.Label,
    )
    val Callout = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 13.sp, color = Palette.SecondaryLabel,
    )
    val Caption = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 11.sp, letterSpacing = 0.01.em, color = Palette.SecondaryLabel,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = Palette.Yolk,
    secondary = Palette.Yolk,
    background = Palette.Background,
    surface = Palette.Glass,
    onPrimary = Palette.OnYolk,
    onSecondary = Palette.OnYolk,
    onBackground = Palette.Label,
    onSurface = Palette.Label,
    onSurfaceVariant = Palette.SecondaryLabel,
    error = Palette.Red,
)

private val PfanneTypography = Typography(
    displaySmall = Type.LargeTitle,
    headlineMedium = Type.LargeTitle,
    titleLarge = Type.Title,
    titleMedium = Type.Headline,
    bodyLarge = Type.Body,
    bodyMedium = Type.Callout,
    bodySmall = Type.Caption,
    labelLarge = Type.Headline,
    labelMedium = Type.Body,
    labelSmall = Type.Caption,
)

@Composable
fun PfanneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = PfanneTypography,
        content = content,
    )
}
