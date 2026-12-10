package com.tiagohenriques.project.timermasterlab.ui.subScreens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import com.tiagohenriques.project.timermasterlab.data.models.Session
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils
import com.tiagohenriques.project.timermasterlab.ui.utils.shareStartListFile
import com.tiagohenriques.project.timermasterlab.ui.theme.raceAccentGradient
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SessionResultsScreen(navController: NavHostController) {
    val viewModel: SessionResultViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is SessionResultViewModel.UiEvent.Message ->
                    Toast.makeText(context, event.text, Toast.LENGTH_LONG).show()
                is SessionResultViewModel.UiEvent.ShareFile ->
                    shareStartListFile(context, event.file, event.subject)
            }
        }
    }

    LaunchedEffect(uiState.sessions, uiState.selectedSession) {
        if (uiState.selectedSession == null) {
            uiState.sessions.maxByOrNull { it.sessionId }?.let { latest ->
                viewModel.setSelectedSession(latest.sessionId)
            }
        }
    }

    SessionResultsContent(
        uiState = uiState,
        onSelectSession = viewModel::setSelectedSession,
        onGroupBy = viewModel::setGroupBy,
        onShare = { viewModel.exportCurrentResultsToPdf(context) },
        onDelete = viewModel::deleteSession,
    )
}

@Composable
internal fun SessionResultsContent(
    uiState: SessionResultViewModel.SessionResultsUiState,
    onSelectSession: (Long?) -> Unit,
    onGroupBy: (String) -> Unit,
    onShare: () -> Unit,
    onDelete: (Session) -> Unit = {},
) {
    var sessionMenuExpanded by remember { mutableStateOf(false) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<Session?>(null) }
    val selectedSession = uiState.selectedSession
    val sessionDate = selectedSession?.let { Utils.formatSessionDate(it.date) }.orEmpty()
    val allRows = uiState.sections.flatMap { it.items }
    val recordedRows = allRows
        .filter { (it.result.duration ?: 0L) > 0L }
    val averageTime = recordedRows
        .mapNotNull { it.result.duration }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.toLong()

    sessionToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete session?") },
            text = { Text(
                if (session.sharedCode == null) {
                    "This permanently deletes this session and its results from this device."
                } else {
                    "This deletes the shared session from Firebase and its results from this device. Other phones keep their saved local results. An internet connection is required."
                },
            ) },
            confirmButton = {
                TextButton(onClick = {
                    sessionToDelete = null
                    onDelete(session)
                }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { sessionToDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                ) { Text("Cancel") }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .testTag("results-list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "session-selector") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, raceAccentGradient),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "SESSION",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = { sessionMenuExpanded = true },
                                enabled = uiState.sessions.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = when {
                                            selectedSession == null && uiState.sessions.isEmpty() -> "No sessions yet"
                                            selectedSession == null -> "Choose a session"
                                            sessionDate.isNotBlank() -> sessionDate
                                            else -> "Session #${selectedSession.sessionId}"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    if (selectedSession != null && sessionDate.isNotBlank()) {
                                        Text(
                                            text = "Session #${selectedSession.sessionId}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    if (selectedSession?.sharedCode != null) {
                                        Text("Shared session · approximate times", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = sessionMenuExpanded,
                                onDismissRequest = { sessionMenuExpanded = false },
                            ) {
                                uiState.sessions
                                    .sortedByDescending { it.sessionId }
                                    .forEach { session ->
                                        val date = Utils.formatSessionDate(session.date)
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = date.ifBlank { "Session #${session.sessionId}" },
                                                        style = MaterialTheme.typography.bodyLarge,
                                                    )
                                                    if (date.isNotBlank()) {
                                                        Text(
                                                            text = "Session #${session.sessionId}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                onSelectSession(session.sessionId)
                                                sessionMenuExpanded = false
                                            },
                                        )
                                    }
                            }
                        }
                    }
                }
            }

            if (selectedSession == null) {
                item(key = "empty-sessions") {
                    EmptyResultsCard(
                        title = if (uiState.sessions.isEmpty()) "No sessions yet" else "Loading session",
                        message = if (uiState.sessions.isEmpty()) {
                            "Start a time trial or group race to see its results here."
                        } else {
                            "Preparing the latest session results."
                        },
                    )
                }
            } else {
                item(key = "actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { groupMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                                ),
                            ) {
                                Icon(
                                    Icons.Filled.FilterAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.groupBy == "None") "Group results" else "Grouped by ${uiState.groupBy.lowercase()}",
                                    textAlign = TextAlign.Center,
                                )
                            }
                            DropdownMenu(
                                expanded = groupMenuExpanded,
                                onDismissRequest = { groupMenuExpanded = false },
                            ) {
                                listOf("None", "Age", "Gender", "Category", "Distance").forEach { group ->
                                    DropdownMenuItem(
                                        text = { Text(if (group == "None") "No grouping" else group) },
                                        onClick = {
                                            onGroupBy(group)
                                            groupMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = onShare,
                            enabled = !uiState.isExporting && uiState.totalCount > 0,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(
                                Icons.Filled.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isExporting) "Preparing..." else "Share PDF",
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                item(key = "delete-session") {
                    OutlinedButton(
                        onClick = { sessionToDelete = selectedSession },
                        enabled = !uiState.isDeleting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (uiState.isDeleting) "Deleting..." else "Delete session")
                    }
                }

                if (uiState.totalCount == 0) {
                    item(key = "empty-results") {
                        EmptyResultsCard(
                            title = "No results in this session",
                            message = "There are no saved athlete results for this session.",
                        )
                    }
                } else {
                    item(key = "summary") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ResultMetric(
                                modifier = Modifier.weight(1f),
                                label = "Recorded times",
                                value = "${recordedRows.size} / ${uiState.totalCount}",
                            )
                            ResultMetric(
                                modifier = Modifier.weight(1f),
                                label = "Average · all distances",
                                value = averageTime?.let(Utils::formatResultDuration) ?: "Not available",
                            )
                        }
                    }

                    item(key = "leaderboard-heading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(20.dp),
                            )
                            Text(
                                text = "Leaderboard",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (uiState.groupBy == "None") "Fastest first" else "Rank within group",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (uiState.groupBy == "None") {
                        val rows = uiState.sections.firstOrNull()?.items.orEmpty()
                        itemsIndexed(
                            rows,
                            key = { _, row -> "${row.result.sessionId}-${row.result.athleteId}" },
                        ) { index, row ->
                            val rank = if ((row.result.duration ?: 0L) > 0L) index + 1 else null
                            LeaderboardCard(rank, row.result, row.athlete)
                        }
                    } else {
                        uiState.sections.forEach { section ->
                            item(key = "header-${section.title}") {
                                GroupHeader(title = section.title, count = section.items.size)
                            }
                            itemsIndexed(
                                section.items,
                                key = { _, row -> "${row.result.sessionId}-${row.result.athleteId}" },
                            ) { index, row ->
                                val rank = if ((row.result.duration ?: 0L) > 0L) index + 1 else null
                                LeaderboardCard(rank, row.result, row.athlete)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyResultsCard(
    modifier: Modifier = Modifier,
    title: String,
    message: String,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ResultMetric(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun GroupHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$count ${if (count == 1) "athlete" else "athletes"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LeaderboardCard(rank: Int?, result: SessionResult, athlete: Athlete?) {
    val hasRecordedTime = (result.duration ?: 0L) > 0L
    val rankAccent = if (rank == 1) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val statusText = when {
        hasRecordedTime -> "Time recorded"
        result.startedAt != null -> "In progress"
        else -> "Not started"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard-athlete-${result.athleteId}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            rankAccent.copy(alpha = if (rank == 1) 0.8f else 0.5f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = rankAccent.copy(alpha = 0.1f),
                    contentColor = rankAccent,
                    border = BorderStroke(1.5.dp, rankAccent),
                    modifier = Modifier
                        .size(40.dp)
                        .semantics { contentDescription = rank?.let { "Place $it" } ?: "Not ranked" },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = rank?.toString() ?: "–",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = athlete?.name ?: "Athlete #${result.athleteId}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Start number ${result.startOrder} · " +
                            if (result.distance > 0) "${result.distance} m" else "Distance not set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Utils.formatResultDuration(result.duration),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (hasRecordedTime) rankAccent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
