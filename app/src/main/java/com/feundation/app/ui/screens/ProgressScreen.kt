package com.feundation.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.CardGrid
import com.feundation.app.ui.components.CardLabel
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.ScoreTrend
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.StatTile
import com.feundation.app.ui.components.pct
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.blockShape
import com.feundation.app.ui.startQuiz
import com.feundation.app.ui.theme.corner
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

    AppPage("Progress", actions = { TextButton(onClick = { nav.navigate(Routes.PLAN) }) { Text("Study plan") } }) { pad ->
        CardGrid(pad, first = {
            item {
                AppCard(Modifier.arriving(0)) {
                    Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(readiness.toFloat(), size = 112.dp, stroke = 12.dp) {
                            Text(pct(readiness), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(20.dp))
                        Column {
                            Text("Readiness", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                Column(Modifier.arriving(1), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        StatTile("Questions answered", "$seen", Icons.Outlined.Quiz, Modifier.weight(1f), blockShape(0, 2, 0, 2))
                        StatTile("Accuracy", if (seen == 0) "—" else pct(correct.toDouble() / seen), Icons.Outlined.CheckCircle, Modifier.weight(1f), blockShape(0, 2, 1, 2))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        StatTile("Day streak", "$streak", Icons.Outlined.LocalFireDepartment, Modifier.weight(1f), blockShape(1, 2, 0, 3))
                        StatTile("Cards reviewed", "$cards", Icons.Outlined.Style, Modifier.weight(1f), blockShape(1, 2, 1, 3))
                        StatTile("Focus hours", "%.1f".format(focusMin / 60.0), Icons.Outlined.Timer, Modifier.weight(1f), blockShape(1, 2, 2, 3))
                    }
                }
            }
            item {
                AppCard(Modifier.arriving(2)) {
                    Column(Modifier.padding(20.dp)) {
                        CardLabel("Activity", Icons.Outlined.CalendarMonth)
                        Text("Last 16 weeks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        ActivityHeatmap(user.days, t)
                    }
                }
            }
        }, second = {
            item {
                val scores = user.sessions.filter { it.total >= 5 }.takeLast(20).map { (100.0 * it.correct / it.total).roundToInt() }
                AppCard(Modifier.arriving(3)) {
                    Column(Modifier.padding(20.dp)) {
                        CardLabel("Score trend", Icons.Outlined.Insights)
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
            item(span = StaggeredGridItemSpan.FullLine) {
                SectionHeader("Knowledge areas — sorted by where to focus")
            }
            progress.sortedByDescending { it.priority }.forEach { p ->
                item(key = p.topic.id) {
                    AppCard(shape = corner(20.dp), onClick = {
                        nav.startQuiz(vm, p.topic.short, "topic", QuizMode.PRACTICE, QuizEngine.pick(p.topic.questions, 10, user, QuestionSource.ALL))
                    }) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${p.topic.number}. ${p.topic.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        })
    }
}
