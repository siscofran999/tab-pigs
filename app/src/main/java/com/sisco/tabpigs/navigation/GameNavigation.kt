package com.sisco.tabpigs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sisco.tabpigs.ui.components.UpdateReadySnackbar
import com.sisco.tabpigs.ui.screen.MainMenuScreen
import com.sisco.tabpigs.ui.screen.PlayScreen
import com.sisco.tabpigs.ui.screen.SagaMapScreen
import com.sisco.tabpigs.utils.BackgroundMusicManager
import com.sisco.tabpigs.utils.Globals.NAV_MAIN_MENU
import com.sisco.tabpigs.utils.Globals.NAV_PLAY_SCREEN
import com.sisco.tabpigs.utils.Globals.NAV_SAGA_MAP_SCREEN

@Composable
fun GameNavigation(
    isUpdateDownloaded: Boolean = false,
    onRestartToUpdate: () -> Unit = {},
    onDismissUpdateSnackbar: () -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isGameRunning = currentRoute == "$NAV_PLAY_SCREEN/{level}"
    var isMuted by remember { mutableStateOf(false) }
    var isBossBattle by remember { mutableStateOf(false) }

    BackgroundMusicManager(
        isGameRunning = isGameRunning,
        isMuted = isMuted,
        isBossBattle = isGameRunning && isBossBattle
    )

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = NAV_MAIN_MENU) {
            composable(NAV_MAIN_MENU) {
                MainMenuScreen(
                    onPlayClick = { level ->
                        navController.navigate("$NAV_PLAY_SCREEN/$level")
                    },
                    onNavigateToSagaMap = {
                        navController.navigate(NAV_SAGA_MAP_SCREEN)
                    },
                    isMuted = isMuted,
                    onMuteToggle = {
                        isMuted = !isMuted
                    }
                )
            }

            composable(
                route = "$NAV_PLAY_SCREEN/{level}",
                arguments = listOf(
                    navArgument("level") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val selectedLevel = backStackEntry.arguments?.getInt("level") ?: 1
                PlayScreen(
                    onNavigateBack = {
                        isBossBattle = false
                        navController.popBackStack()
                    },
                    onNavigateToSagaMap = {
                        isBossBattle = false
                        navController.navigate(NAV_SAGA_MAP_SCREEN) {
                            popUpTo(NAV_MAIN_MENU) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    selectedLevel = selectedLevel,
                    onBossModeChanged = { inBossArena ->
                        isBossBattle = inBossArena
                    }
                )
            }

            composable(NAV_SAGA_MAP_SCREEN) {
                SagaMapScreen(
                    onNavigateBack = {
                        navController.popBackStack(NAV_MAIN_MENU, inclusive = false)
                    },
                    onLevelClick = { level ->
                        navController.navigate("$NAV_PLAY_SCREEN/$level")
                    }
                )
            }
        }

        // Tampilkan snackbar update hanya saat tidak sedang di arena bermain (Main Menu / Saga Map)
        AnimatedVisibility(
            visible = isUpdateDownloaded && !isGameRunning,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            UpdateReadySnackbar(
                onRestartClick = onRestartToUpdate,
                onDismissClick = onDismissUpdateSnackbar
            )
        }
    }
}
