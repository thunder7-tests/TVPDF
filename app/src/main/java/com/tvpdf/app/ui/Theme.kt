package com.tvpdf.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

val Bg = Color(0xFF0E0F12)
val Surface1 = Color(0xFF1B1D22)
val Surface2 = Color(0xFF2A2D35)
val Accent = Color(0xFFFF5A3C)
val TextMain = Color(0xFFF2F3F5)
val TextDim = Color(0xFFA9ADB8)

private val TvTypography = Typography(
    headlineSmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 20.sp),
    bodyMedium = TextStyle(fontSize = 18.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun TvPdfTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, onPrimary = Color.White,
            background = Bg, onBackground = TextMain,
            surface = Surface1, onSurface = TextMain,
            surfaceVariant = Surface2, onSurfaceVariant = TextDim
        ),
        typography = TvTypography,
        content = content
    )
}
