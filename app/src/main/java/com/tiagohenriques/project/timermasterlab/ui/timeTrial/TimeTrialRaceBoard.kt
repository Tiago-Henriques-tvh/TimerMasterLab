package com.tiagohenriques.project.timermasterlab.ui.timeTrial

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.tiagohenriques.project.timermasterlab.ui.components.liveRaceStatusLabel
import com.tiagohenriques.project.timermasterlab.ui.components.pressScale
import com.tiagohenriques.project.timermasterlab.ui.components.rememberFinishLineScrollState
import com.tiagohenriques.project.timermasterlab.ui.components.rememberStartQueueScrollState
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.subScreens.DraftTimeTrialItem
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils.Companion.formatLiveDuration

internal fun orderFinishLine(
    running: List<DraftTimeTrialItem>,
    finished: List<DraftTimeTrialItem>,
): List<DraftTimeTrialItem> =
    running.sortedBy { it.actualStartOrder } + finished.sortedBy { it.actualStartOrder }

@Composable
fun TimeTrialRaceBoard(
    queued: List<DraftTimeTrialItem>,
    running: List<DraftTimeTrialItem>,
    finished: List<DraftTimeTrialItem>,
    nowMillis: Long,
    split: Boolean,
    onStart: (DraftTimeTrialItem) -> Unit,
    onStop: (DraftTimeTrialItem) -> Unit,
    onIgnore: (DraftTimeTrialItem) -> Unit,
    modifier: Modifier = Modifier,
    onCancelStart: (DraftTimeTrialItem) -> Unit = {},
    raceEndedEarly: Boolean = false,
    controlsEnabled: Boolean = true,
) {
    val gap = LocalUiMetrics.current.gap
    val finishLine = orderFinishLine(running, finished)
    val started = finishLine.mapNotNull { item ->
        item.result?.startedAt?.let { item.athlete.id to it }
    }.toSet()
    val finishScrollState = rememberFinishLineScrollState(started)
    val queueScrollState = rememberStartQueueScrollState(queued.map { it.athlete.id }.toSet())

    if (split) {
        Row(modifier = modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            QueuePane(
                queued = queued,
                onStart = onStart,
                onIgnore = onIgnore,
                controlsEnabled = controlsEnabled,
                listState = queueScrollState,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            FinishPane(
                athletes = finishLine,
                nowMillis = nowMillis,
                onStop = onStop,
                onCancelStart = onCancelStart,
                listState = finishScrollState,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
            )
        }
    } else {
        Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QueuePane(
                queued = queued,
                onStart = onStart,
                onIgnore = onIgnore,
                controlsEnabled = controlsEnabled,
                listState = queueScrollState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            FinishPane(
                athletes = finishLine,
                nowMillis = nowMillis,
                onStop = onStop,
                onCancelStart = onCancelStart,
                listState = finishScrollState,
                raceEndedEarly = raceEndedEarly,
                controlsEnabled = controlsEnabled,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun QueuePane(
    queued: List<DraftTimeTrialItem>,
    onStart: (DraftTimeTrialItem) -> Unit,
    onIgnore: (DraftTimeTrialItem) -> Unit,
    controlsEnabled: Boolean,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    RacePane(
        title = "Next to start",
        count = queued.size,
        status = LiveRaceStatus.Queued,
        emptyText = "No athletes waiting",
        modifier = modifier,
        listState = listState,
    ) {
        items(queued, key = { "q-${it.athlete.id}" }) { item ->
            val isNext = item.athlete.id == queued.firstOrNull()?.athlete?.id
            AthleteRaceRow(
                item = item,
                detail = (if (isNext) "Next to start" else "Waiting to start") +
                    if (item.distance > 0) " · ${item.distance.toInt()} m" else "",
                status = LiveRaceStatus.Queued,
                onStart = { onStart(item) },
                onStop = {},
                onIgnore = { onIgnore(item) },
                onCancelStart = {},
                controlsEnabled = controlsEnabled,
            )
        }
    }
}

@Composable
private fun FinishPane(
    athletes: List<DraftTimeTrialItem>,
    nowMillis: Long,
    onStop: (DraftTimeTrialItem) -> Unit,
    onCancelStart: (DraftTimeTrialItem) -> Unit,
    listState: LazyListState,
    raceEndedEarly: Boolean,
    controlsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val runningIds = athletes
        .filter { (it.result?.duration ?: 0L) == 0L }
        .mapTo(mutableSetOf()) { it.athlete.id }
    val runningCount = runningIds.size
    val status = if (runningCount > 0) LiveRaceStatus.OnCourse else LiveRaceStatus.Finished

    RacePane(
        title = "Finish line",
        count = athletes.size,
        status = status,
        emptyText = "No athletes on course",
        modifier = modifier,
        listState = listState,
    ) {
        items(
            athletes,
            key = {
                // Avoid keeping a finished row as the scroll anchor when it moves to the bottom.
                val state = if (it.athlete.id in runningIds) "running" else "finished"
                "f-$state-${it.athlete.id}"
            },
        ) { item ->
            val isRunning = item.athlete.id in runningIds
            val startedAt = item.result?.startedAt ?: nowMillis
            val clock = if (isRunning) {
                formatLiveDuration(nowMillis - startedAt)
            } else {
                formatLiveDuration(item.result?.duration)
            }
            AthleteRaceRow(
                item = item,
                detail = if (isRunning) {
                    "${liveRaceStatusLabel(LiveRaceStatus.OnCourse)} · $clock"
                } else {
                    "${if (raceEndedEarly) "Time recorded" else liveRaceStatusLabel(LiveRaceStatus.Finished)} · $clock"
                },
                status = if (isRunning) LiveRaceStatus.OnCourse else LiveRaceStatus.Finished,
                onStart = {},
                onStop = { onStop(item) },
                onIgnore = {},
                onCancelStart = { onCancelStart(item) },
                finishedLabel = if (raceEndedEarly) "Recorded" else "Finished",
                controlsEnabled = controlsEnabled,
            )
        }
    }
}

@Composable
private fun RacePane(
    title: String,
    count: Int,
    status: LiveRaceStatus,
    emptyText: String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    rows: LazyListScope.() -> Unit,
) {
    val metrics = LocalUiMetrics.current
    val paneGap = 8.dp
    val paneAccent = if (status == LiveRaceStatus.Queued) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val paneShape = RoundedCornerShape(metrics.cardRadius)
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, paneShape)
            .border(
                BorderStroke(1.5.dp, paneAccent.copy(alpha = 0.8f)),
                paneShape,
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(paneGap),
    ) {
        LiveRacePaneHeader(title = title, count = count, status = status)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(if (title == "Finish line") "finish-line-list" else "start-queue-list"),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(paneGap),
        ) {
            if (count == 0) {
                item(key = "empty-$title") {
                    Text(
                        text = emptyText,
                        style = metrics.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            rows()
        }
    }
}

@Composable
private fun AthleteRaceRow(
    item: DraftTimeTrialItem,
    detail: String,
    status: LiveRaceStatus,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onIgnore: () -> Unit,
    onCancelStart: () -> Unit,
    finishedLabel: String = "Finished",
    controlsEnabled: Boolean,
) {
    val metrics = LocalUiMetrics.current
    val interaction = remember { MutableInteractionSource() }
    val isQueued = status == LiveRaceStatus.Queued
    val isRunning = status == LiveRaceStatus.OnCourse
    Card(
        onClick = {
            when (status) {
                LiveRaceStatus.Queued -> onStart()
                LiveRaceStatus.OnCourse -> onStop()
                LiveRaceStatus.Finished -> Unit
            }
        },
        enabled = controlsEnabled && status != LiveRaceStatus.Finished,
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
                .heightIn(min = 54.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrderBadge(item.startOrder, liveRaceStatusColor(status))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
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

            if (isQueued || isRunning) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                ) {
                    IconButton(
                        onClick = if (isQueued) onIgnore else onCancelStart,
                        enabled = controlsEnabled,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isQueued) "Exclude ${item.athlete.name} from this race" else "Cancel start for ${item.athlete.name}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier.width(metrics.buttonWidth),
                contentAlignment = Alignment.CenterEnd,
            ) {
                when {
                    isQueued -> LiveRaceActionButton(
                        label = "Start",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onStart,
                        enabled = controlsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    isRunning -> LiveRaceActionButton(
                        label = "Stop",
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        onClick = onStop,
                        enabled = controlsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    finishedLabel == "Finished" -> FinishedRaceBadge()
                    else -> Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(metrics.cardRadius),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = finishedLabel, style = metrics.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderBadge(order: Int, accent: Color) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        contentColor = accent,
        border = BorderStroke(1.5.dp, accent),
    ) {
        Box(
            modifier = Modifier.size(34.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = order.toString(),
                style = LocalUiMetrics.current.label,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
