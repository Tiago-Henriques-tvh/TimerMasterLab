package com.tiagohenriques.project.timermasterlab.ui.subScreens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.data.shared.SharedAction
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceLifecycle
import com.tiagohenriques.project.timermasterlab.ui.groupRace.GroupRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalUiMetrics
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.timeTrial.TimeTrialRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.theme.positiveActionColors

@Composable
fun SharedTimeTrialScreen(navController: NavHostController, groupRace: Boolean = false) {
    val viewModel: SharedTimeTrialViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val state by viewModel.state.collectAsState()
    var code by rememberSaveable { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<Pair<SharedAction, String?>?>(null) }
    val trial = state.trial
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val connected = state.connection.connected && state.connection.clockOffsetMillis != null
    val enabled = connected && state.watching && !state.busy && trial != null && !trial.ended
    val split = LocalWindowSize.current.widthClass != WindowSize.WidthClass.Compact

    LiveRaceLifecycle(
        clockRunning = trial?.athletes?.any { it.startedAt != null && it.duration == null } == true && !trial.ended,
        hasEnded = trial?.ended == true,
        busy = state.busy,
        onLeaveBeforeStart = { navController.navigateUp() },
    )
    BackHandler(enabled = trial?.ended == true && !state.saved) {}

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
            if (state.code != null) {
                Text(
                    text = "Shared Session: ${state.code}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            clipboard.setText(AnnotatedString(state.code.orEmpty()))
                            Toast.makeText(context, "Session code copied", Toast.LENGTH_SHORT).show()
                        },
                )
            }
            if (trial != null) {
                val draft = trial.toDraft()
                val keys = trial.athletes.mapIndexed { index, athlete -> (index.toLong() + 1) to athlete.key }.toMap()
                val queued = draft.filter { it.result == null && !it.isIgnored }
                val running = draft.filter { it.result != null && it.result.duration == null }
                val finished = draft.filter { it.result?.duration != null }
                val firstStart = trial.athletes.mapNotNull { it.startedAt }.minOrNull()
                val finalTime = trial.athletes.mapNotNull { item ->
                    item.startedAt?.let { start -> item.duration?.let { start + it } }
                }.maxOrNull()
                val clockTime = if (trial.ended) finalTime ?: state.nowMillis else state.nowMillis
                RaceClockHeader(
                    sessionTime = firstStart?.let { (clockTime - it).coerceAtLeast(0L) } ?: 0L,
                    hasEnded = trial.ended,
                    isSaving = state.busy || state.saving || (trial.ended && !state.saved && state.saveError == null),
                    saveError = trial.ended && !state.saved && state.saveError != null,
                    canAbort = draft.isNotEmpty(),
                    actionEnabled = if (trial.ended) true else enabled,
                    groupRace = groupRace,
                    onAbortOrDone = {
                        when {
                            trial.ended && !state.saved -> viewModel.retrySave()
                            trial.ended -> navController.navigateUp()
                            else -> pendingAction = SharedAction.END to null
                        }
                    },
                )
                if (!connected || !state.watching) {
                    Text(
                        "Disconnected or synchronizing. Race controls are unavailable.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                state.saveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!connected && state.error != null) {
                    TextButton(onClick = viewModel::reconnect) { Text("Retry connection") }
                } else if (connected && !state.watching && state.error != null) {
                    TextButton(onClick = viewModel::retryWatching) { Text("Retry session") }
                }
                if (groupRace) {
                    GroupRaceBoard(
                        draft = trial.toGroupDraft(),
                        nowMillis = state.nowMillis,
                        split = split,
                        onStart = { viewModel.act(SharedAction.START_GROUP, it.toString()) },
                        onStop = { viewModel.act(SharedAction.STOP, keys[it.athlete.id]) },
                        onCancelStart = { pendingAction = SharedAction.RESET_GROUP to it.toString() },
                        raceEndedEarly = trial.endedEarly,
                        controlsEnabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TimeTrialRaceBoard(
                        queued = queued,
                        running = running,
                        finished = finished,
                        nowMillis = state.nowMillis,
                        split = split,
                        onStart = { viewModel.act(SharedAction.START, keys[it.athlete.id]) },
                        onStop = { viewModel.act(SharedAction.STOP, keys[it.athlete.id]) },
                        onIgnore = { pendingAction = SharedAction.IGNORE to keys[it.athlete.id] },
                        onCancelStart = { pendingAction = SharedAction.RESET to keys[it.athlete.id] },
                        raceEndedEarly = trial.endedEarly,
                        controlsEnabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (state.code != null) {
                Text(state.error ?: "Waiting for session data.")
                if (connected && state.error != null) {
                    TextButton(onClick = viewModel::retryWatching) { Text("Retry session") }
                } else if (!connected && state.error != null) {
                    TextButton(onClick = viewModel::reconnect) { Text("Retry connection") }
                }
                TextButton(onClick = { navController.navigateUp() }) { Text("Back") }
            }
        }
    }

    if (state.code == null) {
        AlertDialog(
            onDismissRequest = { if (!state.busy) navController.navigateUp() },
            title = { Text("Shared session") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Create a session using this phone's start list, or join with a session code.")
                    Text("New codes have 8 letters and numbers. Anyone with the code can view and control the session; share it privately. Shared times are approximate.", style = MaterialTheme.typography.bodySmall)
                    Text(if (connected) "Connected" else "Disconnected or synchronizing clock")
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (!connected && state.error != null) {
                        TextButton(onClick = viewModel::reconnect) { Text("Retry connection") }
                    }
                    state.recoveryCode?.let { recoveryCode ->
                        Text("If creation was interrupted, try joining this code before creating another session: $recoveryCode")
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(recoveryCode))
                            code = recoveryCode
                        }) { Text("Use recovery code") }
                    }
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Session code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = { viewModel.join(code, groupRace) },
                        enabled = connected && !state.busy && code.isNotBlank(),
                        colors = ButtonDefaults.textButtonColors(contentColor = positiveActionColors.container),
                    ) { Text("Join session") }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.create(groupRace) },
                    enabled = connected && !state.busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = positiveActionColors.container),
                ) {
                    Text("Create session")
                }
            },
            dismissButton = {
                TextButton(onClick = { navController.navigateUp() }, enabled = !state.busy) { Text("Cancel") }
            },
        )
    }

    pendingAction?.let { (action, key) ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(when (action) {
                SharedAction.END -> "End the shared race?"
                SharedAction.IGNORE -> "Exclude this athlete?"
                SharedAction.RESET_GROUP -> "Cancel group start?"
                else -> "Cancel this athlete's start?"
            }) },
            text = { Text(if (action == SharedAction.END) {
                "Running times will be stopped and saved. Athletes who did not start will be excluded. This affects every connected phone."
            } else if (action == SharedAction.RESET_GROUP) {
                "Return group $key to the waiting list? Their running times will be discarded on every connected phone."
            } else {
                "This change affects every connected phone."
            }) },
            confirmButton = {
                TextButton(
                    onClick = { pendingAction = null; viewModel.act(action, key) },
                    enabled = enabled,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel") } },
        )
    }
}
