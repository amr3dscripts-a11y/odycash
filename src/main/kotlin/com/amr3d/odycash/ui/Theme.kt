package com.amr3d.odycash.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

val AppFont = FontFamily(Font("fonts/NotoSansArabic-Regular.ttf"), Font("fonts/NotoSansArabic-Bold.ttf", FontWeight.Bold))
private val Dark = darkColorScheme(primary = Color(0xFFF5851F), onPrimary = Color(0xFF1A1206), background = Color(0xFF17171A),
    surface = Color(0xFF1D1D21), surfaceVariant = Color(0xFF2A2A2F), onSurface = Color(0xFFF4F1EA), onSurfaceVariant = Color(0xFFCFCAC0),
    outline = Color(0x33FFFFFF), error = Color(0xFFE06B5F))
private val Light = lightColorScheme(primary = Color(0xFFD96A0C), onPrimary = Color.White, background = Color(0xFFF7F0E2),
    surface = Color(0xFFFFFDF8), surfaceVariant = Color(0xFFF5EDDD), onSurface = Color(0xFF26211A), onSurfaceVariant = Color(0xFF564D3E),
    outline = Color(0x4D3A2D19), error = Color(0xFFB53A2E))

@Composable
fun OdyTheme(dark: Boolean, content: @Composable () -> Unit) {
    val b = Typography()
    fun s(t: androidx.compose.ui.text.TextStyle) = t.copy(fontFamily = AppFont)
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = Typography(
            titleLarge = s(b.titleLarge), titleMedium = s(b.titleMedium), bodyLarge = s(b.bodyLarge), bodyMedium = s(b.bodyMedium),
            bodySmall = s(b.bodySmall), labelLarge = s(b.labelLarge), labelMedium = s(b.labelMedium), headlineSmall = s(b.headlineSmall),
        ),
        content = content,
    )
}
