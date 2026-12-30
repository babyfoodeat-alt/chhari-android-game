package com.chhari.game.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.chhari.game.players.PlayerColor

object ChhariColors {
    val DeepWalnut = Color(0xFF21120A)
    val RichMahogany = Color(0xFF361D10)
    val CarvedWood = Color(0xFF4F2C17)
    val WarmWood = Color(0xFF6E4022)
    val BrassGold = Color(0xFFD9A33E)
    val BrightGold = Color(0xFFF6CB62)
    val Parchment = Color(0xFFF3E2C3)
    val ParchmentAlt = Color(0xFFE7CE9F)
    val ParchmentMuted = Color(0xFFCBB189)
    val TextLight = Color(0xFFFFF5E4)
    val TextMuted = Color(0xFFD5BE9B)
    val SafeXMark = Color(0xFF8E2B1E)
    val SuccessGreen = Color(0xFF2E9E5B)
    val DangerRed = Color(0xFFD63B30)
    val PanelSurface = Color(0xFF2E190E)
    val PanelSurfaceAlt = Color(0xFF3F2414)
    val StickWhite = Color(0xFFF6EEDF)
    val StickWood = Color(0xFFA06435)
    val StickWoodDark = Color(0xFF6E401E)
}

fun PlayerColor.composePrimary(): Color = Color(this.hexPrimary)
fun PlayerColor.composeLight(): Color = Color(this.hexLight)
fun PlayerColor.composeDark(): Color = Color(this.hexDark)

private val ChhariDarkScheme = darkColorScheme(
    primary = ChhariColors.BrassGold,
    onPrimary = ChhariColors.DeepWalnut,
    secondary = ChhariColors.WarmWood,
    onSecondary = ChhariColors.TextLight,
    background = ChhariColors.DeepWalnut,
    onBackground = ChhariColors.TextLight,
    surface = ChhariColors.PanelSurface,
    onSurface = ChhariColors.TextLight,
    surfaceVariant = ChhariColors.PanelSurfaceAlt,
    onSurfaceVariant = ChhariColors.TextMuted,
    error = ChhariColors.DangerRed,
)

private val ChhariTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = 2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 1.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun ChhariTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChhariDarkScheme,
        typography = ChhariTypography,
        content = content,
    )
}
