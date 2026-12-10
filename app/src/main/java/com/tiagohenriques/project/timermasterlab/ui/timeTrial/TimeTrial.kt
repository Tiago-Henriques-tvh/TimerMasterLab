package com.tiagohenriques.project.timermasterlab.ui.timeTrial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Grading
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.tiagohenriques.project.timermasterlab.data.models.Type
import com.tiagohenriques.project.timermasterlab.navigation.TimerMasterLabAppScreens
import com.tiagohenriques.project.timermasterlab.ui.components.HeaderCard
import com.tiagohenriques.project.timermasterlab.ui.components.RaceSectionHeading
import com.tiagohenriques.project.timermasterlab.ui.components.ScreenCard
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.theme.TimerMasterLabTheme

data class TimeTrialScreen(
    val title: String,
    val route: String,
    val icon: ImageVector,
    val description: String,
)

val timeTrialScreensList = listOf(
    TimeTrialScreen(
        title = "Start List",
        description = "Prepare athletes and distances",
        icon = Icons.AutoMirrored.Filled.Grading,
        route = "${TimerMasterLabAppScreens.StartList.name}/${Type.fromTypeToString(Type.TIME_TRIAL)}",
    ),
    TimeTrialScreen(
        title = "Begin Time Trial",
        description = "Start and time athletes individually",
        icon = Icons.Default.SkipNext,
        route = TimerMasterLabAppScreens.BeginTimeTrial.name,
    ),
    TimeTrialScreen(
        title = "Session Results",
        description = "Review and share recorded times",
        icon = Icons.Default.Analytics,
        route = TimerMasterLabAppScreens.SessionResults.name,
    ),
)

@Composable
fun TimeTrial(navController: NavHostController) {
    var showSharedChoice by remember { mutableStateOf(false) }
    val windowSize = LocalWindowSize.current

    val horizontalPadding = when (windowSize.widthClass) {
        WindowSize.WidthClass.Compact -> 16.dp
        WindowSize.WidthClass.Medium -> 24.dp
        WindowSize.WidthClass.Expanded -> 32.dp
    }

    val visible = remember { mutableStateListOf<Boolean>() }
    LaunchedEffect(Unit) {
        visible.clear()
        repeat(timeTrialScreensList.size) { visible.add(false) }
        timeTrialScreensList.indices.forEach { i ->
            kotlinx.coroutines.delay(60L * i)
            visible[i] = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding)
            .padding(vertical = 16.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 12.dp, top = 4.dp)
        ) {
            item {
                HeaderCard(
                    title = "Time Trial",
                    subtitle = "Individual starts. Every second counts.",
                )
            }
            item {
                RaceSectionHeading()
            }
            items(
                items = timeTrialScreensList,
                key = { it.route }
            ) { screen ->
                val index = timeTrialScreensList.indexOfFirst { it.route == screen.route }
                val show = index >= 0 && index < visible.size && visible[index]

                AnimatedVisibility(
                    visible = show,
                    enter = fadeIn(animationSpec = tween(220)) +
                        slideInVertically(animationSpec = tween(220)) { it / 4 },
                ) {
                    ScreenCard(
                        title = screen.title,
                        description = screen.description,
                        icon = screen.icon,
                        statusLabel = when (index) {
                            0 -> "PREPARE ATHLETES"
                            1 -> "READY TO LAUNCH"
                            else -> "REVIEW SESSION"
                        },
                        actionLabel = when (index) {
                            0 -> "VIEW LIST"
                            1 -> "START RACE"
                            else -> "RESULTS"
                        },
                        onClick = {
                            if (screen.route == TimerMasterLabAppScreens.BeginTimeTrial.name) {
                                showSharedChoice = true
                            } else {
                                navController.navigate(screen.route)
                            }
                        },
                        accentIndex = index,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                    )
                }

            }
        }
    }
    if (showSharedChoice) {
        AlertDialog(
            onDismissRequest = { showSharedChoice = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("Share this time trial?") },
            text = { Text("Use a shared session to start and stop athletes from different phones.") },
            confirmButton = {
                TextButton(onClick = {
                    showSharedChoice = false
                    navController.navigate(TimerMasterLabAppScreens.SharedTimeTrial.name)
                }, colors = ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary)) {
                    Text("Shared session")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSharedChoice = false
                    navController.navigate(TimerMasterLabAppScreens.BeginTimeTrial.name)
                }, colors = ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)) {
                    Text("This phone only")
                }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TimeTrialPreview() {
    TimerMasterLabTheme {
        TimeTrial(
            navController = NavHostController(LocalContext.current),
        )
    }
}
