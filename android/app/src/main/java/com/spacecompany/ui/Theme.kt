package com.spacecompany.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.spacecompany.R
import com.spacecompany.game.Res

/** Mission-control palette: near-black hull, warm off-white type, signal orange. */
object Hud {
    val Void = Color(0xFF06080C)
    val Panel = Color(0xFF0C1016)
    val PanelHi = Color(0xFF121821)
    val Line = Color(0xFF1D2530)
    val LineStrong = Color(0xFF2B3542)

    val Text = Color(0xFFE9E5DA)
    val TextDim = Color(0xFF8C95A3)
    val TextFaint = Color(0xFF55606F)

    val Signal = Color(0xFFFF6A2B)
    val Amber = Color(0xFFF2A93B)
    val Sand = Color(0xFFF1D58A)
    val Blue = Color(0xFF4C8DFF)
    val Nominal = Color(0xFF59D2C4)
    val Alert = Color(0xFFFF4A3D)

    /** The four-band stripe used as the company livery. */
    val Livery = listOf(Alert, Signal, Amber, Blue)

    fun of(r: Res): Color = when (r) {
        Res.Energy -> Sand
        Res.Oil -> Color(0xFFC9935A)
        Res.Metal -> Color(0xFFAEB8C6)
        Res.Gem -> Color(0xFF59D2C4)
        Res.Charcoal -> Color(0xFFB29A8C)
        Res.Wood -> Color(0xFF93C47D)
        Res.Silicon -> Color(0xFFD9C9A3)
        Res.Lunarite -> Color(0xFF9DB3D9)
        Res.Methane -> Color(0xFF86CFA0)
        Res.Titanium -> Color(0xFFB8A7D9)
        Res.Gold -> Color(0xFFE5BE55)
        Res.Silver -> Color(0xFFD3D9E2)
        Res.Hydrogen -> Color(0xFF63BFE6)
        Res.Helium -> Color(0xFFEE93B3)
        Res.Ice -> Color(0xFFCDEEF6)
        Res.Science -> Blue
        Res.RocketFuel -> Color(0xFFFF8B54)
    }
}

val PlexSans = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
)

val PlexCondensed = FontFamily(
    Font(R.font.ibm_plex_sans_condensed_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_condensed_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_condensed_semibold, FontWeight.SemiBold),
)

val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

/** Small uppercase tracking labels, like stencilled panel markings. */
val Stencil = TextStyle(
    fontFamily = PlexCondensed,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    letterSpacing = 1.6.sp,
)

/** Telemetry readouts. */
val Readout = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 13.sp)

private val typography = Typography(
    headlineSmall = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = 2.sp),
    titleLarge = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = 1.5.sp),
    titleMedium = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 1.2.sp),
    titleSmall = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 1.sp),
    bodyLarge = TextStyle(fontFamily = PlexSans, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = PlexSans, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = PlexSans, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.4.sp),
    labelMedium = TextStyle(fontFamily = PlexCondensed, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.2.sp),
    labelSmall = Stencil,
)

private val scheme = darkColorScheme(
    primary = Hud.Signal,
    onPrimary = Color(0xFF1A0A02),
    primaryContainer = Color(0xFF3A1B0C),
    onPrimaryContainer = Color(0xFFFFD2BC),
    secondary = Hud.TextDim,
    onSecondary = Hud.Void,
    secondaryContainer = Hud.PanelHi,
    onSecondaryContainer = Hud.Text,
    background = Hud.Void,
    onBackground = Hud.Text,
    surface = Hud.Void,
    onSurface = Hud.Text,
    surfaceVariant = Hud.Panel,
    onSurfaceVariant = Hud.TextDim,
    surfaceContainerLowest = Hud.Void,
    surfaceContainerLow = Hud.Panel,
    surfaceContainer = Hud.Panel,
    surfaceContainerHigh = Hud.PanelHi,
    surfaceContainerHighest = Hud.PanelHi,
    outline = Hud.LineStrong,
    outlineVariant = Hud.Line,
    error = Hud.Alert,
)

@Composable
fun SpaceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
