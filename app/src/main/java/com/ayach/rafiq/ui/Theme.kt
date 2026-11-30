package com.ayach.rafiq.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayach.rafiq.R

/** Palette from the UI direction doc (ideas/rafiq-ui.md): mint sky, sky-blue companion, cream sheet, navy actions. */
object C {
    val Sky1 = Color(0xFFBDEEF2)
    val Sky2 = Color(0xFFE6F8F1)
    val Sheet = Color(0xFFF8F6F0)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF20232F)
    val Muted = Color(0xFF6D7180)
    val Line = Color(0xFFE7E3D8)
    val Navy = Color(0xFF23263A)
    val Accent = Color(0xFF1F9E86)
    val Error = Color(0xFFC4402F)
    val Blob1 = Color(0xFFA6E7FB)
    val Blob2 = Color(0xFF3DB6E6)
    val Face = Color(0xFF1B1D26)
    val Cheek = Color(0x8CFF9FB8)
    val RafiqBubble = Color(0xFFDDF3FB)
}

/** One margin for every screen (Ayach's rule: one unified safe area). */
val Margin = 20.dp
val ScreenPadding = PaddingValues(horizontal = Margin)
val CardShape = RoundedCornerShape(22.dp)
val ButtonShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalTextApi::class)
private fun readex(weight: Int) = Font(
    R.font.readex_pro,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
val Readex = FontFamily(readex(400), readex(500), readex(700))

private val base = TextStyle(fontFamily = Readex, color = C.Ink)
private val typography = Typography(
    headlineMedium = base.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleLarge = base.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = base.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    bodyLarge = base.copy(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 23.sp),
    labelLarge = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    labelMedium = base.copy(fontSize = 13.sp, lineHeight = 18.sp, color = C.Muted),
)

@Composable
fun RafiqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Navy, onPrimary = Color.White, background = C.Sheet, surface = C.Card,
            onSurface = C.Ink, onBackground = C.Ink, outline = C.Line, error = C.Error,
        ),
        typography = typography,
    ) {
        // The app is Arabic-first: force RTL regardless of the device language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
