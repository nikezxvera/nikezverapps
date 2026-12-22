package com.nikopick.zamoled.ui

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikopick.zamoled.gen.Palette
import com.nikopick.zamoled.gen.Palettes

// Below Android 12 there is no Material You, so the "Material You" palette and the accents are the trio's own colours.
private val Fallback = darkColorScheme(
    primary = Color(0xFF3DF5D0),
    onPrimary = Color(0xFF00110D),
    primaryContainer = Color(0xFF16312C),
    onPrimaryContainer = Color(0xFF3DF5D0),
    secondary = Color(0xFF9BFFE8),
    tertiary = Color(0xFFB388FF),
    tertiaryContainer = Color(0xFF2A2438),
    onTertiaryContainer = Color(0xFFE4D6FF),
)

/** Condensed bold for headings, monospace for captions, the system face for reading. */
private val Condensed = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Normal),
)
private val Mono = FontFamily.Monospace

private val AppTypography = Typography().run {
    copy(
        // the clock on a wallpaper
        displayLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 74.sp, lineHeight = 74.sp),
        // the app's name
        displayMedium = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 48.sp, letterSpacing = (-1.44).sp),
        // page titles
        displaySmall = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 38.sp),
        // names on a picture
        headlineLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 33.sp),
        headlineMedium = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 31.sp),
        headlineSmall = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 31.sp),
        // section headings
        titleLarge = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
        // nothing in the app is smaller than 14
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = Mono, fontSize = 14.sp, lineHeight = 21.sp),
        labelSmall = TextStyle(fontFamily = Mono, fontSize = 14.sp, lineHeight = 21.sp),
    )
}

// One corner radius across Purrcast, Zamoled and Maps and Cats.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Material 3 dark scheme with every background surface forced to true black. */
@Composable
fun ZamoledTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context) else Fallback
    val scheme = remember(base) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF070709),
            surfaceContainer = Color(0xFF0D0D10),
            surfaceContainerHigh = Color(0xFF151519),
            surfaceContainerHighest = Color(0xFF1E1E24),
            outlineVariant = Color.White.copy(alpha = 0.14f),
            // AAA: every caption at 9:1 or better on black
            onSurfaceVariant = Color(0xFFAEAEB8),
            // the family accent shared with Purrcast and Maps and Cats
            primary = Color(0xFF3DF5D0),
            onPrimary = Color(0xFF00110D),
            primaryContainer = Color(0xFF16312C),
            onPrimaryContainer = Color(0xFF3DF5D0),
            // calm tonal colours for chips, segmented buttons and tonal buttons: dim teal, soft text
            secondaryContainer = Color(0xFF123A33),
            onSecondaryContainer = Color(0xFFD9F7F0),
        ).also {
            Palettes.you = Palette(
                "you", "Material You",
                intArrayOf(base.primary.toArgb(), base.tertiary.toArgb(), base.secondary.toArgb()),
            )
        }
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}
