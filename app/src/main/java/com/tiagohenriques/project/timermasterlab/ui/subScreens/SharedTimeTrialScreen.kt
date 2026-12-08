package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.data.shared.SharedAction
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.components.LiveRaceLifecycle
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.timeTrial.TimeTrialRaceBoard
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils.Companion.formatLiveDuration

@Composable
fun SharedTimeTrialScreen(navController: NavHostController) {
    val viewModel: SharedTimeTrialViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val state by viewModel.state.collectAsState()
    var code by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<Pair<SharedAction, String?>?>(null) }
    val trial = state.trial
    val clipboard = LocalClipboardManager.current
    val connected = state.connection.connected && state.connection.clockOffsetMillis != null
    val enabled = connected && state.watching && !state.busy && trial != null && !trial.ended

    BackHandler(enabled = trial?.ended == true && !state.saved) {}

    LiveRaceLifecycle(
        clockRunning = trial?.athletes?.any { it.startedAt != null && it.duration == null } == true && !trial.ended,
        hasEnded = trial?.ended == true,
        busy = state.busy,
        onLeaveBeforeStart = { navController.navigateUp() },
    )
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Shared time trial", style = MaterialTheme.typography.titleLarge)
        Text("Times are approximate: phones use an estimate of Firebase server time.", style = MaterialTheme.typography.bodySmall)
        Text(if (connected) "Connected" else "Disconnected or synchronizing clock")
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!connected && state.error != null) {
            TextButton(onClick = viewModel::reconnect) { Text("Retry connection") }
        }
        if (state.code == null) {
            Text("Create a session using this phone's start list, or join with a session code.")
            state.recoveryCode?.let { recoveryCode ->
                Text("If creation was interrupted, try joining this code before creating another session: $recoveryCode")
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(recoveryCode))
                    code = recoveryCode
                }) { Text("Use recovery code") }
            }
            Button(onClick = viewModel::create, enabled = connected && !state.busy) { Text("Create shared session") }
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Session code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { viewModel.join(code) }, enabled = connected && !state.busy && code.isNotBlank()) {
                Text("Join session")
            }
        } else {
            Text("Session code: ${state.code}", style = MaterialTheme.typography.bodyMedium)
            Text("Anyone with this code can view and control the race. Share it privately.", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { clipboard.setText(AnnotatedString(state.code.orEmpty())) }) { Text("Copy code") }
            if (trial == null) {
                Text("Waiting for session data.")
            } else {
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
                Text("Race clock: ${formatLiveDuration(firstStart?.let { clockTime - it } ?: 0L)}")
                if (trial.ended) {
                    Text(if (state.saved) "Results saved on this phone." else "Saving results on this phone...")
                    if (!state.saved && state.error != null) {
                        OutlinedButton(onClick = viewModel::retrySave) { Text("Retry saving") }
                    }
                    Button(onClick = { navController.navigateUp() }, enabled = state.saved) { Text("Done") }
                } else {
                    OutlinedButton(onClick = { pendingAction = SharedAction.END to null }, enabled = enabled) {
                        Text("End race")
                    }
                }
                TimeTrialRaceBoard(
                    queued = queued,
                    running = running,
                    finished = finished,
                    nowMillis = state.nowMillis,
                    split = LocalWindowSize.current.widthClass != WindowSize.WidthClass.Compact,
                    onStart = { viewModel.act(SharedAction.START, keys[it.athlete.id]) },
                    onStop = { viewModel.act(SharedAction.STOP, keys[it.athlete.id]) },
                    onIgnore = { pendingAction = SharedAction.IGNORE to keys[it.athlete.id] },
                    onCancelStart = { pendingAction = SharedAction.RESET to keys[it.athlete.id] },
                    raceEndedEarly = trial.endedEarly,
                    controlsEnabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    pendingAction?.let { (action, key) ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(when (action) {
                SharedAction.END -> "End the shared race?"
                SharedAction.IGNORE -> "Exclude this athlete?"
                else -> "Cancel this athlete's start?"
            }) },
            text = { Text(if (action == SharedAction.END) {
                "Running times will be stopped and saved. Athletes who did not start will be excluded. This affects every connected phone."
            } else {
                "This change affects every connected phone."
            }) },
            confirmButton = {
                TextButton(onClick = { pendingAction = null; viewModel.act(action, key) }, enabled = enabled) {
                    Text("Confirm")
                }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel") } },
        )
    }
}
