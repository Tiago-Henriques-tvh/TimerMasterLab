package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceLifecycle
import com.tiagohenriques.project.timermasterlab.ui.groupRace.GroupRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize

@Composable
fun BeginGroupRaceScreen(navController: NavHostController) {
    val viewModel: BeginGroupRaceViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val uiState by viewModel.uiState.collectAsState()
    val sessionTime by viewModel.sessionTime.collectAsState()
    val nowMillis by viewModel.nowMillis.collectAsState()
    var showAbortConfirm by rememberSaveable { mutableStateOf(false) }
    var groupToReset by rememberSaveable { mutableStateOf<Int?>(null) }
    val split = LocalWindowSize.current.widthClass != WindowSize.WidthClass.Compact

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
                groupRace = true,
                onAbortOrDone = {
                    if (uiState.saveError) viewModel.abortTrial()
                    else if (!uiState.hasEnded) showAbortConfirm = true
                    else navController.navigateUp()
                },
            )
            if (uiState.saveError) {
                Text("Could not save the session. Retry before leaving.", color = MaterialTheme.colorScheme.error)
            }
            if (uiState.resetStartError) {
                Text("Could not cancel the group start. Try again.", color = MaterialTheme.colorScheme.error)
            }
            GroupRaceBoard(
                draft = if (uiState.abortRequested) uiState.draft.filter { it.result?.startedAt != null } else uiState.draft,
                nowMillis = nowMillis,
                split = split,
                onStart = viewModel::startAthletes,
                onStop = viewModel::stopAthlete,
                onCancelStart = { groupToReset = it },
                raceEndedEarly = uiState.abortRequested,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showAbortConfirm) {
        AlertDialog(
            onDismissRequest = { showAbortConfirm = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("End the race early?") },
            text = { Text("Running timers will stop now. Their current times will be saved and ranked as results, even though these athletes may not have finished. Athletes who did not start will be excluded. If no one started, the session will be discarded.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAbortConfirm = false
                        viewModel.abortTrial()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("End race", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAbortConfirm = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                ) {
                    Text("Keep racing")
                }
            },
        )
    }
    if (groupToReset != null) {
        AlertDialog(
            onDismissRequest = { groupToReset = null },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
            title = { Text("Cancel group start?") },
            text = { Text("Return group $groupToReset to the waiting list? Their current running times will be discarded.") },
            confirmButton = {
                TextButton(onClick = {
                    groupToReset?.let(viewModel::cancelGroupStart)
                    groupToReset = null
                }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Cancel start")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { groupToReset = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                ) { Text("Keep running") }
            },
        )
    }
}
