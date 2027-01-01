package com.zaraai.assistant.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zaraai.assistant.ui.screens.ChatHistoryScreen
import com.zaraai.assistant.ui.screens.CodeModeScreen
import com.zaraai.assistant.ui.screens.HomeScreen
import com.zaraai.assistant.ui.screens.SettingsScreen
import com.zaraai.assistant.ui.viewmodel.MainViewModel
import com.zaraai.assistant.ui.viewmodel.ZaraHudViewModel

object Routes {
    const val HOME = "home"
    const val CODE = "code"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

@Composable
fun ZaraNavGraph(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val hudViewModel: ZaraHudViewModel = viewModel()
    val pendingCode by viewModel.pendingCodePrompt.collectAsState()

    LaunchedEffect(pendingCode) {
        if (pendingCode != null) {
            viewModel.consumePendingCodePrompt()
            navController.navigate(Routes.CODE)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
            fadeIn(animationSpec = tween(220)) +
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(240))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(220))
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180)) +
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(220))
        }
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                hudViewModel = hudViewModel,
                onOpenCode = { navController.navigate(Routes.CODE) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.CODE) {
            CodeModeScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HISTORY) {
            ChatHistoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenThread = { threadId ->
                    viewModel.loadThread(threadId)
                    hudViewModel.loadThread(threadId)
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                hudViewModel = hudViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
