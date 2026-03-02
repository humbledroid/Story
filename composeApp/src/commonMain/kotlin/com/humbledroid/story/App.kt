package com.humbledroid.story

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.humbledroid.story.navigation.DayRoute
import com.humbledroid.story.navigation.LocalSharedTransitionScope
import com.humbledroid.story.navigation.OnboardingRoute
import com.humbledroid.story.navigation.SplashRoute
import com.humbledroid.story.navigation.TimelineRoute
import com.humbledroid.story.presentation.board.BoardScreen
import com.humbledroid.story.presentation.board.BoardViewModel
import com.humbledroid.story.presentation.onboarding.OnboardingScreen
import com.humbledroid.story.presentation.onboarding.OnboardingViewModel
import com.humbledroid.story.presentation.splash.SplashScreen
import com.humbledroid.story.presentation.theme.StoryAppTheme
import com.humbledroid.story.presentation.timeline.TimelineScreen
import com.humbledroid.story.presentation.timeline.TimelineViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(
    // null = still checking, true = has identity, false = no identity
    hasIdentity: Boolean? = null,
    qrScannerContent: @Composable (onResult: (String) -> Unit, scanKey: Int) -> Unit = { _, _ -> }
) {
    StoryAppTheme {
        val backStack = remember { mutableStateListOf<Any>(SplashRoute) }

        // Once the identity check resolves, replace splash with the right destination
        LaunchedEffect(hasIdentity) {
            if (hasIdentity == null) return@LaunchedEffect
            backStack.clear()
            backStack.add(if (hasIdentity) TimelineRoute else OnboardingRoute)
        }

        SharedTransitionLayout(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    popTransitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    predictivePopTransitionSpec = { _ ->
                        fadeIn() togetherWith fadeOut()
                    },
                    entryProvider = entryProvider {
                        entry<SplashRoute> {
                            SplashScreen()
                        }

                        entry<OnboardingRoute> {
                            val viewModel = koinViewModel<OnboardingViewModel>()
                            OnboardingScreen(
                                viewModel = viewModel,
                                onPaired = {
                                    backStack.clear()
                                    backStack.add(TimelineRoute)
                                },
                                qrScannerContent = qrScannerContent
                            )
                        }

                        entry<TimelineRoute> {
                            val viewModel = koinViewModel<TimelineViewModel>()
                            TimelineScreen(
                                viewModel = viewModel,
                                onDaySelected = { day ->
                                    backStack.add(DayRoute(day.date, day.dayNumber))
                                }
                            )
                        }

                        entry<DayRoute> { route ->
                            val viewModel = koinViewModel<BoardViewModel>()
                            BoardScreen(
                                viewModel = viewModel,
                                date = route.date,
                                dayNumber = route.dayNumber,
                                onBack = { backStack.removeLastOrNull() }
                            )
                        }
                    }
                )
            }
        }
    }
}
