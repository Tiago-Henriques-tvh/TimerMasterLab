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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import com.tiagohenriques.project.timermasterlab.ui.theme.positiveActionColors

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
    @Composable get() = positiveActionColors.container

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
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .background(liveRaceStatusColor(status).copy(alpha = 0.14f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = count.toString(),
                style = LocalUiMetrics.current.label,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
