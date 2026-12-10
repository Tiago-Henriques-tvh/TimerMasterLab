package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.R
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics

enum class LiveRaceStatus {
    Queued,
    OnCourse,
    Finished,
}

@Composable
fun FinishedRaceBadge(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.chaquered),
        contentDescription = "Finished",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(LocalUiMetrics.current.cardRadius))
            .blur(2.dp),
    )
}

val liveRaceStartColor: Color
    @Composable get() = MaterialTheme.colorScheme.primary

@Composable
fun liveRaceStatusColor(status: LiveRaceStatus): Color = when (status) {
    LiveRaceStatus.Queued -> MaterialTheme.colorScheme.tertiary
    LiveRaceStatus.OnCourse -> MaterialTheme.colorScheme.secondary
    LiveRaceStatus.Finished -> MaterialTheme.colorScheme.primary
}

@Composable
fun liveRaceStatusContentColor(status: LiveRaceStatus): Color = when (status) {
    LiveRaceStatus.Queued -> MaterialTheme.colorScheme.onTertiary
    LiveRaceStatus.OnCourse -> MaterialTheme.colorScheme.onSecondary
    LiveRaceStatus.Finished -> MaterialTheme.colorScheme.onPrimary
}

fun liveRaceStatusLabel(status: LiveRaceStatus): String = when (status) {
    LiveRaceStatus.Queued -> "Waiting to start"
    LiveRaceStatus.OnCourse -> "On course"
    LiveRaceStatus.Finished -> "Finished"
}

@Composable
fun LiveRacePaneHeader(title: String, count: Int, status: LiveRaceStatus) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = when (status) {
                LiveRaceStatus.Queued -> Icons.Default.HourglassTop
                LiveRaceStatus.OnCourse -> Icons.AutoMirrored.Filled.DirectionsRun
                LiveRaceStatus.Finished -> Icons.Default.CheckCircle
            },
            contentDescription = null,
            tint = liveRaceStatusColor(status),
            modifier = Modifier
                .padding(end = 8.dp)
                .size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurfaceVariant,
            border = BorderStroke(1.dp, liveRaceStatusColor(status).copy(alpha = 0.55f)),
        ) {
            Box(modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)) {
                Text(text = count.toString(), style = LocalUiMetrics.current.label)
            }
        }
    }
}

@Composable
fun LiveRaceActionButton(
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val metrics = LocalUiMetrics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .pressScale(interaction)
            .widthIn(min = metrics.buttonWidth)
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(metrics.cardRadius),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) containerColor.copy(alpha = 0.82f) else containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Text(text = label, style = metrics.label, maxLines = 1)
    }
}
