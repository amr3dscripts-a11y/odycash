package com.amr3d.odycash.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** احتواء تلقائي: الواجهة كلها (الأحجام والخطوط) بتتكبّر وتتصغّر مع حجم النافذة، بحد أدنى ٠٫٧ وأقصى ١٫٤. */
@Composable
fun ResponsiveScale(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val s = minOf(maxWidth.value / 1280f, maxHeight.value / 760f).coerceIn(0.7f, 1.4f)
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density * s, d.fontScale)) { content() }
    }
}
