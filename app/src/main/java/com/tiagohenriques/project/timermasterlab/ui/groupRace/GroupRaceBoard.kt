package com.tiagohenriques.project.timermasterlab.ui.groupRace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceActionButton
import com.tiagohenriques.project.timermasterlab.ui.components.FinishedRaceBadge
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRacePaneHeader
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceStatus
import com.tiagohenriques.project.timermasterlab.ui.components.liveRaceStatusColor
import com.tiagohenriques.project.timermasterlab.ui.components.liveRaceStartColor
import com.tiagohenriques.project.timermasterlab.ui.components.pressScale
import com.tiagohenriques.project.timermasterlab.ui.components.rememberFinishLineScrollState
import com.tiagohenriques.project.timermasterlab.ui.components.rememberStartQueueScrollState
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.subScreens.DraftGroupRaceItem
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils.Companion.formatLiveDuration

private data class GroupRaceRow(
    val item: DraftGroupRaceItem,
    val isGroupLeader: Boolean,
    val canCancelGroup: Boolean,
)

@Composable
fun GroupRaceBoard(
    draft: List<DraftGroupRaceItem>,
    nowMillis: Long,
    split: Boolean,
    onStart: (Int) -> Unit,
    onStop: (DraftGroupRaceItem) -> Unit,
    modifier: Modifier = Modifier,
    onCancelStart: (Int) -> Unit = {},
    raceEndedEarly: Boolean = false,
    controlsEnabled: Boolean = true,
) {
    val metrics = LocalUiMetrics.current
    val grouped = draft.sortedBy { it.startOrder }.groupBy { it.startOrder }
    val waiting = grouped.filterValues { athletes -> athletes.none { it.result?.startedAt != null } }
    val active = grouped.filterValues { athletes -> athletes.any { it.result?.startedAt != null } }
    val started = draft.mapNotNull { item ->
        item.result?.startedAt?.let { item.athlete.id to it }
    }.toSet()
    val finishScrollState = rememberFinishLineScrollState(started)
    val queueScrollState = rememberStartQueueScrollState(
        waiting.values.flatten().map { it.athlete.id }.toSet(),
    )

    if (split) {
        Row(modifier = modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(metrics.gap)) {
            GroupRacePane(
                title = "Next to start",
                groups = waiting,
                nowMillis = nowMillis,
                isStartQueue = true,
                listState = queueScrollState,
                onStart = onStart,
                onStop = onStop,
                onCancelStart = onCancelStart,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            GroupRacePane(
                title = "Finish line",
                groups = active,
                nowMillis = nowMillis,
                isStartQueue = false,
                listState = finishScrollState,
                onStart = onStart,
                onStop = onStop,
                onCancelStart = onCancelStart,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
            )
        }
    } else {
        val paneGap = 1.dp
        Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(paneGap)) {
            GroupRacePane(
                title = "Next to start",
                groups = waiting,
                nowMillis = nowMillis,
                isStartQueue = true,
                listState = queueScrollState,
                onStart = onStart,
                onStop = onStop,
                onCancelStart = onCancelStart,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            GroupRacePane(
                title = "Finish line",
                groups = active,
                nowMillis = nowMillis,
                isStartQueue = false,
                listState = finishScrollState,
                onStart = onStart,
                onStop = onStop,
                onCancelStart = onCancelStart,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun GroupRacePane(
    title: String,
    groups: Map<Int, List<DraftGroupRaceItem>>,
    nowMillis: Long,
    isStartQueue: Boolean,
    onStart: (Int) -> Unit,
    onStop: (DraftGroupRaceItem) -> Unit,
    onCancelStart: (Int) -> Unit,
    raceEndedEarly: Boolean,
    controlsEnabled: Boolean,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val metrics = LocalUiMetrics.current
    val compact = LocalWindowSize.current.widthClass == WindowSize.WidthClass.Compact
    val gap = if (compact) 1.dp else 4.dp
    val athletes = groups.toSortedMap().flatMap { (_, groupAthletes) ->
        groupAthletes.mapIndexed { index, athlete ->
            GroupRaceRow(
                item = athlete,
                isGroupLeader = index == 0,
                canCancelGroup = !isStartQueue && index == 0 && groupAthletes.all {
                    it.result?.startedAt != null && (it.result.duration ?: 0L) <= 0L
                },
            )
        }
    }
    val paneStatus = when {
        isStartQueue -> LiveRaceStatus.Queued
        athletes.any { (it.item.result?.duration ?: 0L) == 0L } -> LiveRaceStatus.OnCourse
        else -> LiveRaceStatus.Finished
    }

    Column(
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.surfaceContainerLow,
                RoundedCornerShape(metrics.cardRadius),
            )
            .border(
                BorderStroke(
                    1.5.dp,
                    if (isStartQueue) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.8f)
                    },
                ),
                RoundedCornerShape(metrics.cardRadius),
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        LiveRacePaneHeader(title = title, count = athletes.size, status = paneStatus)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(if (isStartQueue) "start-queue-list" else "finish-line-list"),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            if (athletes.isEmpty()) {
                item(key = "empty-$title") {
                    Text(
                        text = if (isStartQueue) "No athletes waiting" else "No athletes on course",
                        style = metrics.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(athletes, key = { it.item.athlete.id }) { row ->
                GroupRaceAthleteRow(
                    row = row,
                    nowMillis = nowMillis,
                    isStartQueue = isStartQueue,
                    onStart = { onStart(row.item.startOrder) },
                    onStop = { onStop(row.item) },
                    onCancelStart = { onCancelStart(row.item.startOrder) },
                    raceEndedEarly = raceEndedEarly,
                    controlsEnabled = controlsEnabled,
                )
            }
        }
    }
}

@Composable
private fun GroupRaceAthleteRow(
    row: GroupRaceRow,
    nowMillis: Long,
    isStartQueue: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onCancelStart: () -> Unit,
    raceEndedEarly: Boolean,
    controlsEnabled: Boolean,
) {
    val metrics = LocalUiMetrics.current
    val item = row.item
    val startedAt = item.result?.startedAt
    val duration = item.result?.duration
    val running = startedAt != null && (duration == null || duration == 0L)
    val finished = duration != null && duration > 0L
    val status = when {
        running -> LiveRaceStatus.OnCourse
        finished -> LiveRaceStatus.Finished
        else -> LiveRaceStatus.Queued
    }
    val detail = when {
        isStartQueue -> "Group ${item.startOrder}" +
            if (item.distance > 0) " · ${item.distance.toInt()} m" else ""
        running -> "Group ${item.startOrder} · ${formatLiveDuration(nowMillis - (startedAt ?: nowMillis))}"
        finished -> "Group ${item.startOrder} · ${formatLiveDuration(duration)}"
        else -> "Group ${item.startOrder} · Waiting"
    }
    val interaction = remember { MutableInteractionSource() }

    Card(
        onClick = {
            when {
                isStartQueue && row.isGroupLeader -> onStart()
                !isStartQueue && running -> onStop()
            }
        },
        enabled = controlsEnabled && ((isStartQueue && row.isGroupLeader) || (!isStartQueue && running)),
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction),
        shape = RoundedCornerShape(metrics.cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(
            1.dp,
            liveRaceStatusColor(status).copy(alpha = 0.28f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupBadge(item.startOrder, liveRaceStatusColor(status))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = item.athlete.name,
                    style = metrics.title,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detail,
                    style = metrics.body,
                    color = liveRaceStatusColor(status),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (row.canCancelGroup) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                ) {
                    IconButton(onClick = onCancelStart, enabled = controlsEnabled, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel start for group ${item.startOrder}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier.width(120.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                when {
                    isStartQueue && row.isGroupLeader -> LiveRaceActionButton(
                        label = "Start group",
                        containerColor = liveRaceStartColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onStart,
                        enabled = controlsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    isStartQueue -> StatusSlot(text = "Group start")
                    running -> LiveRaceActionButton(
                        label = "Stop",
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        onClick = onStop,
                        enabled = controlsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    finished && !raceEndedEarly -> FinishedRaceBadge()
                    finished -> StatusSlot(text = "Recorded", isFinished = true)
                    else -> StatusSlot(text = "Not started")
                }
            }
        }
    }
}

@Composable
private fun StatusSlot(text: String, isFinished: Boolean = false) {
    val metrics = LocalUiMetrics.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(metrics.cardRadius),
        color = if (isFinished) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (isFinished) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = text, style = metrics.label, maxLines = 1)
        }
    }
}

@Composable
private fun GroupBadge(groupOrder: Int, accent: Color) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        contentColor = accent,
        border = BorderStroke(1.5.dp, accent),
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = groupOrder.toString(),
                style = LocalUiMetrics.current.label,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
