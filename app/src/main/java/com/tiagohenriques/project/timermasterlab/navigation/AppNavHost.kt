package com.tiagohenriques.project.timermasterlab.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.tiagohenriques.project.timermasterlab.data.models.Type
import com.tiagohenriques.project.timermasterlab.ui.HomeScreen
import com.tiagohenriques.project.timermasterlab.ui.components.ProvideCompactRaceMetrics
import com.tiagohenriques.project.timermasterlab.ui.groupRace.GroupRace
import com.tiagohenriques.project.timermasterlab.ui.settings.SettingsScreen
import com.tiagohenriques.project.timermasterlab.ui.subScreens.BeginGroupRaceScreen
import com.tiagohenriques.project.timermasterlab.ui.subScreens.BeginTimeTrialScreen
import com.tiagohenriques.project.timermasterlab.ui.subScreens.SessionResultsScreen
import com.tiagohenriques.project.timermasterlab.ui.subScreens.StartListScreen
import com.tiagohenriques.project.timermasterlab.ui.subScreens.SharedTimeTrialScreen
import com.tiagohenriques.project.timermasterlab.ui.timeTrial.TimeTrial

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    changeTheme: () -> Unit,
    isDarkTheme: Boolean,
    fileLoggingEnabled: Boolean,
    onFileLoggingChange: (Boolean) -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = TimerMasterLabAppScreens.Home.name,
        modifier = modifier,
        enterTransition = {
            fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 10 }
        },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = { fadeIn(tween(180)) },
        popExitTransition = {
            fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { it / 10 }
        },
    ) {
        // Home
        composable(TimerMasterLabAppScreens.Home.name) {
            HomeScreen(navController = navController)
        }
        // Group Race
        composable(TimerMasterLabAppScreens.GroupRace.name) {
            GroupRace(navController = navController)
        }
        // Time Trial
        composable(TimerMasterLabAppScreens.TimeTrial.name) {
            TimeTrial(navController = navController)
        }
        // Start List - expects a "mode" parameter (e.g. TimeTrial or GroupRace)
        composable(
            route = "${TimerMasterLabAppScreens.StartList.name}/{mode}",
            arguments = listOf(navArgument("mode") { type = NavType.StringType })
        ) { backStackEntry ->
            val mode = backStackEntry.arguments?.getString("mode") ?: Type.TIME_TRIAL.toString()
            StartListScreen(navController = navController, mode = mode)
        }
        // Begin Time Trial
        composable(TimerMasterLabAppScreens.BeginTimeTrial.name) {
            ProvideCompactRaceMetrics {
                BeginTimeTrialScreen(navController = navController)
            }
        }
        composable(TimerMasterLabAppScreens.SharedTimeTrial.name) {
            ProvideCompactRaceMetrics {
                SharedTimeTrialScreen(navController = navController)
            }
        }
        // Begin Group Race
        composable(TimerMasterLabAppScreens.BeginGroupRace.name)
        {
            ProvideCompactRaceMetrics {
                BeginGroupRaceScreen(navController = navController)
            }
            composable(TimerMasterLabAppScreens.SharedGroupRace.name) {
                ProvideCompactRaceMetrics {
                    SharedTimeTrialScreen(navController = navController, groupRace = true)
                }
            }
        }
        // Session Results
        composable(TimerMasterLabAppScreens.SessionResults.name) {
            SessionResultsScreen(navController = navController)
        }
        // Settings
        composable(TimerMasterLabAppScreens.Settings.name) {
            SettingsScreen(
                changeTheme = { isBlackTheme -> changeTheme() },
                isBlackTheme = isDarkTheme,
                fileLoggingEnabled = fileLoggingEnabled,
                onFileLoggingChange = onFileLoggingChange,
            )
        }
    }
}
