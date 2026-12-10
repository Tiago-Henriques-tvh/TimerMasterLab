package com.tiagohenriques.project.timermasterlab.ui.groupRace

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.tiagohenriques.project.timermasterlab.data.models.Type
import com.tiagohenriques.project.timermasterlab.navigation.TimerMasterLabAppScreens
import com.tiagohenriques.project.timermasterlab.ui.components.HeaderCard
import com.tiagohenriques.project.timermasterlab.ui.components.RaceSectionHeading
import com.tiagohenriques.project.timermasterlab.ui.components.ScreenCard
import com.tiagohenriques.project.timermasterlab.ui.responsive.LocalWindowSize
import com.tiagohenriques.project.timermasterlab.ui.responsive.WindowSize
import com.tiagohenriques.project.timermasterlab.ui.theme.TimerMasterLabTheme

data class GroupRaceScreen(
    val title: String,
    val route: String,
    val icon: ImageVector,
    val description: String,
)

val groupRaceScreensList = listOf(
    GroupRaceScreen(
        title = "Start List",
        description = "Prepare groups and distances",
        icon = Icons.AutoMirrored.Filled.Grading,
        route = "${TimerMasterLabAppScreens.StartList.name}/${Type.fromTypeToString(Type.GROUP_RACE)}",
    ),
    GroupRaceScreen(
        title = "Begin Group Race",
        description = "Start groups and time each athlete",
        icon = Icons.Default.SkipNext,
        route = TimerMasterLabAppScreens.BeginGroupRace.name,
    ),
    GroupRaceScreen(
        title = "Session Results",
        description = "Review and share recorded times",
        icon = Icons.Default.Analytics,
        route = TimerMasterLabAppScreens.SessionResults.name,
    ),
)

@Composable
fun GroupRace(navController: NavHostController) {
    val windowSize = LocalWindowSize.current
    var showSharedChoice by rememberSaveable { mutableStateOf(false) }

    val horizontalPadding = when (windowSize.widthClass) {
        WindowSize.WidthClass.Compact -> 16.dp
        WindowSize.WidthClass.Medium -> 24.dp
        WindowSize.WidthClass.Expanded -> 32.dp
    }

    val visible = remember { mutableStateListOf<Boolean>() }
    LaunchedEffect(Unit) {
        visible.clear()
        repeat(groupRaceScreensList.size) { visible.add(false) }
        groupRaceScreensList.indices.forEach { i ->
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
                    title = "Group Race",
                    subtitle = "Start together. Time every athlete.",
                    groupRace = true,
                )
            }
            item {
                RaceSectionHeading()
            }
            items(
                items = groupRaceScreensList,
                key = { it.route }
            ) { screen ->
                val index = groupRaceScreensList.indexOfFirst { it.route == screen.route }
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
                            0 -> "PREPARE GROUPS"
                            1 -> "READY FOR START"
                            else -> "REVIEW SESSION"
                        },
                        actionLabel = when (index) {
                            0 -> "VIEW LIST"
                            1 -> "START RACE"
                            else -> "RESULTS"
                        },
                        onClick = {
                            if (screen.route == TimerMasterLabAppScreens.BeginGroupRace.name) {
                                showSharedChoice = true
                            } else {
                                navController.navigate(screen.route)
                            }
                        },
                        accentIndex = index,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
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
            title = { Text("Share this group race?") },
            text = { Text("Use a shared session to start groups and stop athletes from different phones.") },
            confirmButton = {
                TextButton(onClick = {
                    showSharedChoice = false
                    navController.navigate(TimerMasterLabAppScreens.SharedGroupRace.name)
                }, colors = ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary)) {
                    Text("Shared session")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSharedChoice = false
                    navController.navigate(TimerMasterLabAppScreens.BeginGroupRace.name)
                }, colors = ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)) {
                    Text("This phone only")
                }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun GroupRacePreview() {
    TimerMasterLabTheme {
        GroupRace(
            navController = rememberNavController(),
        )
    }
}
