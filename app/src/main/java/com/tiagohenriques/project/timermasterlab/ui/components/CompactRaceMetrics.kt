package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics

@Composable
fun ProvideCompactRaceMetrics(content: @Composable () -> Unit) {
    val metrics = LocalUiMetrics.current
    fun TextStyle.smaller(): TextStyle = copy(
        fontSize = fontSize * 0.94f,
        lineHeight = if (lineHeight.isSpecified) lineHeight * 0.94f else lineHeight,
    )
    CompositionLocalProvider(
        LocalUiMetrics provides metrics.copy(
            gap = metrics.gap * 0.9f,
            buttonWidth = metrics.buttonWidth * 0.92f,
            icon = metrics.icon * 0.92f,
            cardRadius = metrics.cardRadius * 0.9f,
            title = metrics.title.smaller(),
            body = metrics.body.smaller(),
            label = metrics.label.smaller(),
            clock = metrics.clock.smaller(),
        ),
        content = content,
    )
}
