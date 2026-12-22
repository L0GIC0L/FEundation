package com.feundation.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.QuestionSource
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.ActivityHeatmap
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.ScoreTrend
import com.feundation.app.ui.components.StatTile
import com.feundation.app.ui.components.clickableRounded
import com.feundation.app.ui.components.pct
import com.feundation.app.ui.startQuiz
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(vm: AppViewModel, nav: NavController) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    val t = today()
    val progress = remember(user, content) { Analytics.allProgress(content, user, t) }
    val readiness = Analytics.readiness(progress)
    val (seen, correct) = Analytics.totals(user)
    val streak = Analytics.streak(user, t)
    val focusMin = user.days.values.sumOf { it.focusMin }
    val cards = user.days.values.sumOf { it.cards }

    Scaffold(topBar = { TopAppBar(title = { Text("Progress") }, actions = { TextButton(onClick = { nav.navigate(Routes.PLAN) }) { Text("Study plan") } }) }) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 330.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                OutlinedCard {
                    Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(readiness.toFloat(), size = 112.dp, stroke = 12.dp) {
                            Text(pct(readiness), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(20.dp))
                        Column {
                            Text("Readiness", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Exam-weighted share of questions you got right on your latest attempt. Unseen questions count as not yet mastered.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Questions answered", "$seen", Icons.Outlined.Quiz, Modifier.weight(1f))
                        StatTile("Accuracy", if (seen == 0) "—" else pct(correct.toDouble() / seen), Icons.Outlined.CheckCircle, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Day streak", "$streak", Icons.Outlined.LocalFireDepartment, Modifier.weight(1f))
                        StatTile("Cards reviewed", "$cards", Icons.Outlined.Style, Modifier.weight(1f))
                        StatTile("Focus hours", "%.1f".format(focusMin / 60.0), Icons.Outlined.Timer, Modifier.weight(1f))
                    }
                }
            }
            item {
                OutlinedCard {
                    Column(Modifier.padding(20.dp)) {
                        Text("Activity", style = MaterialTheme.typography.titleLarge)
                        Text("Last 16 weeks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        ActivityHeatmap(user.days, t)
                    }
                }
            }
            item {
                val scores = user.sessions.filter { it.total >= 5 }.takeLast(20).map { (100.0 * it.correct / it.total).roundToInt() }
                OutlinedCard {
                    Column(Modifier.padding(20.dp)) {
                        Text("Score trend", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (scores.isEmpty()) "Finish a quiz of 5+ questions to start the chart." else "Last ${scores.size} sessions · dashed line = 70%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        ScoreTrend(scores)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Knowledge areas — sorted by where to focus", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }
            progress.sortedByDescending { it.priority }.forEach { p ->
                item(key = p.topic.id) {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.clickableRounded {
                                nav.startQuiz(vm, p.topic.short, "topic", QuizMode.PRACTICE, QuizEngine.pick(p.topic.questions, 10, user, QuestionSource.ALL))
                            }.padding(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${p.topic.number}. ${p.topic.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                                Text("${p.topic.minQ}–${p.topic.maxQ} q", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(6.dp))
                            MasteryBar(
                                p.mastery,
                                label = "Mastery ${pct(p.mastery)} · accuracy ${p.accuracy?.let { pct(it) } ?: "—"} · ${p.attempted}/${p.topic.questions.size} seen" +
                                    (user.confidence[p.topic.id]?.takeIf { it > 0 }?.let { " · confidence $it/5" } ?: ""),
                            )
                        }
                    }
                }
            }
        }
    }
}
