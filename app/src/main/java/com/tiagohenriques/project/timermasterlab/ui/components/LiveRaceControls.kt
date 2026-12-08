package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics

enum class LiveRaceStatus {
    Queued,
    OnCourse,
    Finished,
}

val liveRaceStartColor: Color
    @Composable get() = MaterialTheme.colorScheme.secondary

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
