package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceActionButton
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.timeTrial.TimeTrialRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils.Companion.formatLiveDuration

@Composable
fun BeginTimeTrialScreen(navController: NavHostController) {
    val viewModel: BeginTimeTrialViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val uiState by viewModel.uiState.collectAsState()
    val sessionTime by viewModel.sessionTime.collectAsState()
    val nowMillis by viewModel.nowMillis.collectAsState()
    var showAbortConfirm by rememberSaveable { mutableStateOf(false) }
    var athleteToIgnore by remember { mutableStateOf<DraftTimeTrialItem?>(null) }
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

    BackHandler(enabled = uiState.abortRequested && !uiState.hasEnded) {}
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = LocalUiMetrics.current.screenPadding,
                    vertical = if (split) LocalUiMetrics.current.screenPadding else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (split) 12.dp else 2.dp),
        ) {
            RaceClockHeader(
                sessionTime = sessionTime,
                hasEnded = uiState.hasEnded,
                isSaving = uiState.isSaving,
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
            TimeTrialRaceBoard(
                queued = queued,
                running = running,
                finished = finished,
                nowMillis = nowMillis,
                split = split,
                onStart = viewModel::startAthlete,
                onStop = viewModel::stopAthlete,
                onIgnore = { item -> athleteToIgnore = item },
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
}

@Composable
private fun RaceClockHeader(
    sessionTime: Long,
    hasEnded: Boolean,
    isSaving: Boolean,
    saveError: Boolean,
    canAbort: Boolean,
    onAbortOrDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val metrics = LocalUiMetrics.current
        Icon(
            imageVector = Icons.Default.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(metrics.icon),
        )
        Text(
            text = formatLiveDuration(sessionTime),
            style = metrics.clock,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LiveRaceActionButton(
            label = when {
                isSaving -> "Saving"
                saveError -> "Retry save"
                hasEnded -> "Done"
                else -> "Abort"
            },
            containerColor = if (hasEnded) {
                MaterialTheme.colorScheme.primary
            } else {
                Color(0xFFB63F3A)
            },
            onClick = onAbortOrDone,
            enabled = !isSaving && (hasEnded || canAbort),
            contentColor = if (hasEnded) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                Color.White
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
        title = { Text("Abort session?") },
        text = { Text("Running timers will stop and their current times will be saved. Athletes who did not start will be excluded. If no one started, the session will be discarded.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Abort", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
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
        title = { Text("Ignore athlete?") },
        text = { Text("Are you sure you want to ignore $athleteName? They did not appear to start and will be excluded from the session results.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Ignore", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
