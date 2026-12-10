package com.tiagohenriques.project.timermasterlab.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class PositiveActionColors(val container: Color, val content: Color)

val positiveActionColors: PositiveActionColors
    @Composable get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        PositiveActionColors(Color(0xFF96D8AB), Color(0xFF00391C))
    } else {
        PositiveActionColors(Color(0xFF176B42), Color.White)
    }
