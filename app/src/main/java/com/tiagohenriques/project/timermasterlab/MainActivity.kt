package com.tiagohenriques.project.timermasterlab

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tiagohenriques.project.timermasterlab.di.AppViewModelProvider
import com.tiagohenriques.project.timermasterlab.logging.AppLogger
import com.tiagohenriques.project.timermasterlab.domain.UserPreferencesViewModel
import com.tiagohenriques.project.timermasterlab.navigation.AppNavHost
import com.tiagohenriques.project.timermasterlab.navigation.TimerMasterLabAppScreens
import com.tiagohenriques.project.timermasterlab.ui.TopAppBar
import com.tiagohenriques.project.timermasterlab.ui.responsive.ProvideWindowSize
import com.tiagohenriques.project.timermasterlab.ui.theme.TimerMasterLabTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @SuppressLint("ConfigurationScreenWidthHeight")
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: UserPreferencesViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val isDarkTheme = viewModel.isDarkThemeFlow.collectAsState(initial = true).value
            val fileLoggingEnabled by viewModel.isFileLoggingEnabledFlow.collectAsState(
                initial = AppLogger.isEnabled,
            )

            TimerMasterLabTheme(
                darkTheme = isDarkTheme,
            ) {
                ProvideWindowSize {
                    val layoutDirection = LocalLayoutDirection.current
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentScreenTitle = TimerMasterLabAppScreens.fromRoute(
                        backStackEntry?.destination?.route,
                    ).title
                    val currentRoute = backStackEntry?.destination?.route
                    val isHomeScreen = currentRoute == null ||
                        currentRoute == TimerMasterLabAppScreens.Home.name
                    val isLiveRaceScreen = currentRoute in setOf(
                        TimerMasterLabAppScreens.BeginTimeTrial.name,
                        TimerMasterLabAppScreens.SharedTimeTrial.name,
                        TimerMasterLabAppScreens.BeginGroupRace.name,
                        TimerMasterLabAppScreens.SharedGroupRace.name,
                    )
                    val isStartListScreen = backStackEntry?.destination?.route
                        ?.startsWith("${TimerMasterLabAppScreens.StartList.name}/") == true

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        modifier =
                            Modifier.padding(
                                start = WindowInsets.safeDrawing
                                    .asPaddingValues()
                                    .calculateLeftPadding(layoutDirection),
                                end = WindowInsets.safeDrawing
                                    .asPaddingValues()
                                    .calculateRightPadding(layoutDirection),
                            ),
                        topBar = {
                                if (!isLiveRaceScreen && !isStartListScreen && !isHomeScreen) {
                                TopAppBar(
                                    currentScreenTitle = currentScreenTitle,
                                    canNavigateBack = navController.previousBackStackEntry != null && (
                                        currentScreenTitle in listOf(
                                            TimerMasterLabAppScreens.Home.title,
                                            TimerMasterLabAppScreens.GroupRace.title,
                                            TimerMasterLabAppScreens.Settings.title,
                                            TimerMasterLabAppScreens.TimeTrial.title,
                                            TimerMasterLabAppScreens.SessionResults.title
                                        )),
                                    navigateUp = { navController.navigateUp() },
                                )
                            }
                        },
                    ) { innerPadding ->
                        AppNavHost(
                            isDarkTheme = isDarkTheme,
                            changeTheme = { viewModel.changeTheme(!isDarkTheme) },
                            fileLoggingEnabled = fileLoggingEnabled,
                            onFileLoggingChange = { enabled ->
                                AppLogger.setEnabled(applicationContext, enabled)
                                viewModel.changeFileLogging(enabled)
                            },
                            navController = navController,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        )
                    }
                }
            }
        }
    }
}
