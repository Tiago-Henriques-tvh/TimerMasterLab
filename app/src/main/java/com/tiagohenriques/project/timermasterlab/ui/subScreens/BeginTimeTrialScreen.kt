package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceActionButton
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceLifecycle
import com.tiagohenriques.project.timermasterlab.ui.theme.positiveActionColors
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.timeTrial.TimeTrialRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils.Companion.formatLiveDuration
import com.tiagohenriques.project.timermasterlab.ui.theme.raceAccentGradient

@Composable
fun BeginTimeTrialScreen(navController: NavHostController) {
    val viewModel: BeginTimeTrialViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val uiState by viewModel.uiState.collectAsState()
    val sessionTime by viewModel.sessionTime.collectAsState()
    val nowMillis by viewModel.nowMillis.collectAsState()
    var showAbortConfirm by rememberSaveable { mutableStateOf(false) }
    var athleteToIgnore by remember { mutableStateOf<DraftTimeTrialItem?>(null) }
    var athleteToReset by remember { mutableStateOf<DraftTimeTrialItem?>(null) }
    val split = LocalWindowSize.current.widthClass != WindowSize.WidthClass.Compact
    val queued = uiState.draft.filter { it.result?.startedAt == null && !it.isIgnored }
    val running = uiState.draft.filter { item ->
        val result = item.result
        result?.startedAt != null && (result.duration == null || result.duration == 0L)
    }
    val finished = uiState.draft.filter { item ->
        val duration = item.result?.duration
        duration != null && duration > 0L
    }

    LiveRaceLifecycle(
        clockRunning = uiState.clockStarted && !uiState.hasEnded && !uiState.abortRequested,
        hasEnded = uiState.hasEnded,
        busy = uiState.abortRequested || uiState.resettingStart,
        onLeaveBeforeStart = { navController.navigateUp() },
    )
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = LocalUiMetrics.current.screenPadding,
                    vertical = if (split) LocalUiMetrics.current.screenPadding else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (split) 10.dp else 2.dp),
        ) {
            RaceClockHeader(
                sessionTime = sessionTime,
                hasEnded = uiState.hasEnded,
                isSaving = uiState.isSaving || uiState.resettingStart,
                saveError = uiState.saveError,
                canAbort = uiState.draft.isNotEmpty(),
                onAbortOrDone = {
                    if (uiState.saveError) {
                        viewModel.abortTrial()
                    } else if (!uiState.hasEnded) {
                        showAbortConfirm = true
                    } else {
                        navController.navigateUp()
                    }
                },
            )
            if (uiState.saveError) {
                Text("Could not save the session. Retry before leaving.", color = MaterialTheme.colorScheme.error)
            }
            if (uiState.resetStartError) {
                Text("Could not cancel the start. Try again.", color = MaterialTheme.colorScheme.error)
            }
            TimeTrialRaceBoard(
                queued = queued,
                running = running,
                finished = finished,
                nowMillis = nowMillis,
                split = split,
                onStart = viewModel::startAthlete,
                onStop = viewModel::stopAthlete,
                onIgnore = { item -> athleteToIgnore = item },
                onCancelStart = { item -> athleteToReset = item },
                raceEndedEarly = uiState.abortRequested,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showAbortConfirm) {
        AbortSessionDialog(
            onConfirm = {
                showAbortConfirm = false
                viewModel.abortTrial()
            },
            onDismiss = { showAbortConfirm = false },
        )
    }

    if (athleteToIgnore != null) {
        IgnoreAthleteDialog(
            athleteName = athleteToIgnore?.athlete?.name ?: "",
            onConfirm = {
                val item = athleteToIgnore
                athleteToIgnore = null
                if (item != null) {
                    viewModel.ignoreAthlete(item)
                }
            },
            onDismiss = { athleteToIgnore = null },
        )
    }

    if (athleteToReset != null) {
        AlertDialog(
            onDismissRequest = { athleteToReset = null },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
            title = { Text("Cancel athlete start?") },
            text = { Text("Return ${athleteToReset?.athlete?.name} to the waiting list? Their current running time will be discarded.") },
            confirmButton = {
                TextButton(onClick = {
                    athleteToReset?.let(viewModel::cancelAthleteStart)
                    athleteToReset = null
                }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Cancel start")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { athleteToReset = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                ) { Text("Keep running") }
            },
        )
    }
}

@Composable
internal fun RaceClockHeader(
    sessionTime: Long,
    hasEnded: Boolean,
    isSaving: Boolean,
    saveError: Boolean,
    canAbort: Boolean,
    onAbortOrDone: () -> Unit,
    actionEnabled: Boolean = true,
    groupRace: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(listOf(colors.surfaceContainerHigh, accent.copy(alpha = 0.13f), colors.surfaceContainerHigh)),
                shape,
            )
            .border(1.dp, raceAccentGradient, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val metrics = LocalUiMetrics.current
        Box(
            modifier = Modifier
                .background(accent.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (groupRace) Icons.Default.Groups else Icons.Default.Timer,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(metrics.icon),
            )
        }
        Text(
            text = formatLiveDuration(sessionTime),
            style = metrics.clock.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LiveRaceActionButton(
            label = when {
                isSaving -> "Saving"
                saveError -> "Retry save"
                hasEnded -> "Done"
                else -> "End race"
            },
            containerColor = if (hasEnded) {
                positiveActionColors.container
            } else {
                MaterialTheme.colorScheme.error
            },
            onClick = onAbortOrDone,
            enabled = actionEnabled && !isSaving && (hasEnded || canAbort),
            contentColor = if (hasEnded) {
                positiveActionColors.content
            } else {
                MaterialTheme.colorScheme.onError
            },
        )
    }
}

@Composable
private fun AbortSessionDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("End the race early?") },
        text = { Text("Running timers will stop now. Their current times will be saved and ranked as results, even though these athletes may not have finished. Athletes who did not start will be excluded. If no one started, the session will be discarded.") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("End race", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Text("Keep racing")
            }
        },
    )
}

@Composable
private fun IgnoreAthleteDialog(
    athleteName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.PersonOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Exclude athlete from this race?") },
        text = { Text("Remove $athleteName from this race? They will not appear in the session results. Their saved start list entry will not be changed.") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Exclude athlete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Text("Cancel")
            }
        },
    )
}
