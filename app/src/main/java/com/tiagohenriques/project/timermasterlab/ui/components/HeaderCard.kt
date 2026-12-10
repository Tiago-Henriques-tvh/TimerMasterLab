package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics

@Composable
fun HeaderCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    groupRace: Boolean = false,
) {
    val metrics = LocalUiMetrics.current
    val colors = MaterialTheme.colorScheme
    val accent = if (groupRace) colors.secondary else colors.primary
    val accentEnd = if (groupRace) colors.tertiary else colors.secondary
    val shape = RoundedCornerShape(28.dp)
    var targetSweep by remember(groupRace) { mutableFloatStateOf(0f) }
    val sweep by animateFloatAsState(targetSweep, tween(650), label = "raceHeaderSweep")
    LaunchedEffect(groupRace) { targetSweep = 175f }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = metrics.headerHeight)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(colors.surfaceContainerHigh, colors.surfaceContainer, accent.copy(alpha = 0.16f)),
                ),
            )
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), shape),
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
                .size(104.dp),
        ) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(accentEnd.copy(alpha = 0.12f), radius = size.minDimension * 0.47f)
            drawArc(colors.outlineVariant, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                brush = Brush.linearGradient(listOf(accent, accentEnd)),
                startAngle = 135f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (groupRace) {
                drawCircle(
                    color = accentEnd.copy(alpha = 0.75f),
                    radius = size.minDimension * 0.25f,
                    center = center,
                    style = Stroke(3.dp.toPx()),
                )
                drawCircle(accent, radius = 4.dp.toPx(), center = center)
            } else {
                drawLine(accent, center, Offset(center.x + size.width * 0.18f, center.y - size.height * 0.20f), 3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(accent, radius = 4.dp.toPx(), center = center)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 140.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "RACE MODE",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Text(text = title, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif, color = colors.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
