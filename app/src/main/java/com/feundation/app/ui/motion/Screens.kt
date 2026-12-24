package com.feundation.app.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.feundation.app.ui.adaptive.LocalScreenSettled

/**
 * The app's screens. One that is deeper in the app comes in from the side and leaves to it again, with the spring chosen
 * in Settings. From one of the [tabs] to another is no way deeper, so the new one only fades in, a little smaller at first.
 */
@Composable
fun Screens(nav: NavHostController, start: String, tabs: Set<String>, build: NavGraphBuilder.() -> Unit) {
    val moves = decorativeMotion()
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val come = fadeIn(tween(220, 60)).let { if (moves) it + scaleIn(tween(280, 60, LinearOutSlowInEasing), 0.96f) else it }
    val go = fadeOut(tween(90))
    fun AnimatedContentTransitionScope<NavBackStackEntry>.flat() = !moves || (initialState.destination.route in tabs && targetState.destination.route in tabs)
    var left by remember { mutableFloatStateOf(0f) }
    CompositionLocalProvider(LocalScreenLeft provides left) { NavHost(
        nav, start,
        // A solid background, so that screens never show through each other on the way.
        Modifier.onGloballyPositioned { left = it.positionInWindow().x }.background(MaterialTheme.colorScheme.background),
        enterTransition = { if (flat()) come else slideInHorizontally(slide) { it / 3 } + fadeIn(fade) },
        exitTransition = { if (flat()) go else slideOutHorizontally(slide) { -it / 3 } + fadeOut(fade) },
        popEnterTransition = { if (flat()) come else slideInHorizontally(slide) { -it / 3 } + fadeIn(fade) },
        popExitTransition = { if (flat()) go else slideOutHorizontally(slide) { it / 3 } + fadeOut(fade) },
        builder = build,
    ) }
}

/** Where the screens begin in the window, in pixels, for a layout that cannot measure it while its screen slides. */
val LocalScreenLeft = compositionLocalOf { 0f }

/** A screen that knows when it has come to rest, for layouts that follow the hinge. */
fun NavGraphBuilder.screen(route: String, content: @Composable (NavBackStackEntry) -> Unit) = composable(route) { entry ->
    CompositionLocalProvider(LocalScreenSettled provides (transition.currentState == transition.targetState)) { content(entry) }
}
