package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.R
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.theme.raceAccentGradient

@Composable
fun HeaderCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    groupRace: Boolean = false,
) {
    val metrics = LocalUiMetrics.current
    val colors = MaterialTheme.colorScheme
    val accent = Color(0xFFA8CFFF)
    val accentEnd = Color.White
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
                    listOf(colors.surfaceContainerHigh, colors.surfaceContainer, colors.surfaceContainerHigh),
                ),
            )
            .border(2.dp, raceAccentGradient, shape),
    ) {
        Image(
            painter = painterResource(
                if (groupRace) R.drawable.group_race_card_bg else R.drawable.time_trial_card_bg,
            ),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.BottomCenter,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.8f), Color.Black.copy(alpha = 0.65f)),
                    ),
                ),
        )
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
            drawArc(Color.White.copy(alpha = 0.35f), 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                brush = raceAccentGradient,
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
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.18f),
                contentColor = Color.White,
            ) {
                Text(
                    text = if (groupRace) "RACE MODE  //  MASS START" else "RACE MODE  //  ELITE TIMING",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.84f),
                maxLines = 2,
            )
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .width(48.dp)
                    .height(3.dp)
                    .background(raceAccentGradient, RoundedCornerShape(50)),
            )
        }
    }
}
