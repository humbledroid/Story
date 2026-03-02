package com.humbledroid.story.navigation

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalOf
import kotlinx.datetime.LocalDate

data object SplashRoute
data object OnboardingRoute
data object TimelineRoute
data class DayRoute(val date: LocalDate, val dayNumber: Int)

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
