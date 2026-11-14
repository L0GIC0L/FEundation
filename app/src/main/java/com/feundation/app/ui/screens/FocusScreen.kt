package com.feundation.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.day
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.FocusPhase
import com.feundation.app.ui.components.BackTopBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun FocusScreen(vm: AppViewModel, nav: NavController) {
    val focus by vm.focus.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(focus.running) {
        while (focus.running) {
            now = System.currentTimeMillis()
            if (now >= focus.endAt) {
                vm.focusComplete()
                break
            }
            delay(250)
        }
    }
    // Keep the screen awake while a session is running.
    val view = LocalView.current
    DisposableEffect(focus.running) {
        view.keepScreenOn = focus.running
        onDispose { view.keepScreenOn = false }
    }
    val remaining = if (focus.running) (focus.endAt - now).coerceAtLeast(0) else focus.remainingMs
    val progress = 1f - remaining.toFloat() / focus.totalMs.coerceAtLeast(1)

    Scaffold(topBar = { BackTopBar("Focus timer", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (focus.phase == FocusPhase.FOCUS) "Focus" else "Break",
                style = MaterialTheme.typography.titleLarge,
                color = if (focus.phase == FocusPhase.FOCUS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(16.dp))
            ProgressRing(
                progress,
                size = 260.dp,
                stroke = 16.dp,
                color = if (focus.phase == FocusPhase.FOCUS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            ) {
                Text(formatDuration(remaining), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { vm.focusReset() }, modifier = Modifier.height(56.dp)) {
                    Icon(Icons.Outlined.Replay, contentDescription = "Reset")
                }
                FilledIconButton(
                    onClick = { if (focus.running) vm.focusPause() else vm.focusStart() },
                    modifier = Modifier.height(80.dp).widthIn(min = 80.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(),
                ) {
                    Icon(if (focus.running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = if (focus.running) "Pause" else "Start")
                }
                FilledTonalIconButton(
                    onClick = { vm.focusReset(if (focus.phase == FocusPhase.FOCUS) FocusPhase.BREAK else FocusPhase.FOCUS) },
                    modifier = Modifier.height(56.dp),
                ) { Text(if (focus.phase == FocusPhase.FOCUS) "☕" else "⚡") }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "${user.day().focusMin} focus minutes today · ${focus.completedToday} sessions this visit",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedCard(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    SectionHeader("Durations")
                    Text("Focus: ${user.focusMinutes} min", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = user.focusMinutes.toFloat(),
                        onValueChange = { v -> vm.update { it.copy(focusMinutes = v.roundToInt()) } },
                        onValueChangeFinished = { if (!focus.running && focus.phase == FocusPhase.FOCUS) vm.focusReset(FocusPhase.FOCUS) },
                        valueRange = 10f..60f,
                        steps = 9,
                        enabled = !focus.running,
                    )
                    Text("Break: ${user.breakMinutes} min", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = user.breakMinutes.toFloat(),
                        onValueChange = { v -> vm.update { it.copy(breakMinutes = v.roundToInt()) } },
                        onValueChangeFinished = { if (!focus.running && focus.phase == FocusPhase.BREAK) vm.focusReset(FocusPhase.BREAK) },
                        valueRange = 3f..20f,
                        steps = 16,
                        enabled = !focus.running,
                    )
                    Text(
                        "Completed focus blocks count toward your daily activity and streak. Keep this screen open while the timer runs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
