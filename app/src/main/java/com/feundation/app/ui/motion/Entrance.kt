package com.feundation.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** The time a chart takes to draw itself. */
val DRAWING: FiniteAnimationSpec<Float> = tween(700, easing = FastOutSlowInEasing)

/**
 * Runs from 0 to 1 when something appears, for rings that fill and lines that draw themselves, and again for each new
 * [replay]. It does not run again after turning the phone or coming back to the screen. A spring may take it past 1.
 */
@Composable
fun entrance(spec: FiniteAnimationSpec<Float>, replay: String = ""): State<Float> {
    val moves = decorativeMotion()
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    val progress = remember(replay) { Animatable(if (moves && shown != replay) 0f else 1f) }
    LaunchedEffect(progress) {
        shown = replay
        progress.animateTo(1f, spec)
    }
    return progress.asState()
}
