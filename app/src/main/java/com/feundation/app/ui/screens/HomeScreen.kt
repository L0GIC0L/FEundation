package com.feundation.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.QuestionSource
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.Srs
import com.feundation.app.data.day
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.ExamDateDialog
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.TopicBadge
import com.feundation.app.ui.components.formatDay
import com.feundation.app.ui.components.pct
import com.feundation.app.ui.startQuiz
import java.time.LocalTime

@Composable
fun HomeScreen(vm: AppViewModel, nav: NavController) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    val t = today()
    val progress = remember(user, content) { Analytics.allProgress(content, user, t) }
    val readiness = Analytics.readiness(progress)
    val log = user.day(t)
    val streak = Analytics.streak(user, t)
    val due = Srs.dueCount(content.allCards, user, t)
    val queue = remember(user, content) { Srs.buildQueue(content.allCards, user, t) }
    var showDate by rememberSaveable { mutableStateOf(false) }

    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("FEundation") },
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.SEARCH) }) { Icon(Icons.Outlined.Search, contentDescription = "Search") }
                    IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
                },
            )
        },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 330.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("$greeting.", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp))
            }
            // Exam countdown + readiness
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val exam = user.examDate
                            if (exam != null) {
                                val days = exam - t
                                Text(if (days > 0) "$days days" else if (days == 0L) "Exam day!" else "Exam passed", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                                Text("until the FE · ${formatDay(exam, "MMM d")}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { showDate = true }) { Text("Change date") }
                            } else {
                                Text("Set your exam date", style = MaterialTheme.typography.titleLarge)
                                Text("Unlocks a countdown and a week-by-week study plan.", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { showDate = true }) {
                                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Pick date")
                                }
                            }
                        }
                        ProgressRing(readiness.toFloat(), size = 104.dp) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(pct(readiness), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("ready", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            // Today
            item {
                ElevatedCard {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Today", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = if (streak > 0) Color(0xFFF57C00) else MaterialTheme.colorScheme.outline)
                            Text(" $streak-day streak", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressRing((log.answered.toFloat() / user.dailyGoal).coerceAtMost(1f), size = 64.dp, stroke = 7.dp) {
                                Text("${log.answered}", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${log.answered} / ${user.dailyGoal} questions", style = MaterialTheme.typography.titleSmall)
                                Text("$due cards due · ${log.cards} reviewed · ${log.focusMin} focus min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val qs = QuizEngine.pick(content.allQuestions, 10, user, QuestionSource.ALL)
                                nav.startQuiz(vm, "Quick 10", "quiz", QuizMode.PRACTICE, qs)
                            }, modifier = Modifier.weight(1f)) { Text("Quick 10") }
                            FilledTonalButton(
                                onClick = {
                                    vm.startCards("Daily review", queue)
                                    nav.navigate(Routes.CARD_SESSION)
                                },
                                enabled = queue.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) { Text(if (queue.isEmpty()) "Cards done" else "Cards (${queue.size})") }
                        }
                    }
                }
            }
            // Daily challenge
            item {
                val dq = remember(content, t) { QuizEngine.dailyQuestion(content, t) }
                val topic = content.topic(dq.topicId)
                OutlinedCard {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Daily challenge", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            if (log.dailyDone) Icon(Icons.Outlined.CheckCircle, contentDescription = "Done today", tint = MaterialTheme.colorScheme.primary)
                        }
                        Text(topic?.title.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        RichText(dq.stem, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { nav.startQuiz(vm, "Daily challenge", "daily", QuizMode.PRACTICE, listOf(dq)) }) {
                            Text(if (log.dailyDone) "Try again" else "Solve it")
                        }
                    }
                }
            }
            // Focus next
            item {
                val focus = progress.sortedByDescending { it.priority }.take(3)
                OutlinedCard {
                    Column(Modifier.padding(vertical = 16.dp)) {
                        Text("Focus next", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
                        Text("Highest exam weight × lowest mastery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                        focus.forEach { p ->
                            ListItem(
                                headlineContent = { Text(p.topic.title, maxLines = 1) },
                                supportingContent = { MasteryBar(p.mastery, label = "${pct(p.mastery)} mastered · ${p.topic.minQ}–${p.topic.maxQ} exam questions") },
                                leadingContent = { TopicBadge(p.topic.id, p.topic.number) },
                                trailingContent = {
                                    IconButton(onClick = {
                                        val qs = QuizEngine.pick(p.topic.questions, 10, user, QuestionSource.ALL)
                                        nav.startQuiz(vm, p.topic.short, "topic", QuizMode.PRACTICE, qs)
                                    }) { Icon(Icons.Outlined.TipsAndUpdates, contentDescription = "Practice ${p.topic.title}") }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }
            // Mock exams
            item {
                OutlinedCard {
                    Column(Modifier.padding(20.dp)) {
                        Text("Mock exam", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Weighted by the NCEES spec, timed at the real pace (~2.9 min/question), with flagging, a question navigator, scratchpad, and an on-screen reference pane.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                nav.startQuiz(vm, "Full mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 110), 320 * 60_000L)
                            }, modifier = Modifier.weight(1f)) { Text("Full · 110") }
                            FilledTonalButton(onClick = {
                                nav.startQuiz(vm, "Half mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 55), 160 * 60_000L)
                            }, modifier = Modifier.weight(1f)) { Text("Half · 55") }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Study tools", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val missed = Analytics.missedIds(user, content).size
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolTile("Formula sheet", Icons.Outlined.Functions) { nav.navigate(Routes.FORMULAS) }
                    ToolTile("Calculators", Icons.Outlined.Calculate) { nav.navigate(Routes.TOOLS) }
                    ToolTile("Focus timer", Icons.Outlined.Timer) { nav.navigate(Routes.FOCUS) }
                    ToolTile("Study plan", Icons.AutoMirrored.Outlined.EventNote) { nav.navigate(Routes.PLAN) }
                    ToolTile("Exam guide", Icons.AutoMirrored.Outlined.MenuBook) { nav.navigate(Routes.GUIDE) }
                    ToolTile("Mistakes ($missed)", Icons.Outlined.ErrorOutline) { nav.navigate(Routes.questions("mistakes")) }
                    ToolTile("Saved (${user.bookmarks.size})", Icons.Outlined.Bookmark) { nav.navigate(Routes.questions("bookmarks")) }
                    ToolTile("Flashcards", Icons.Outlined.Style) { nav.navigate(Routes.CARDS) }
                }
            }
        }
    }

    if (showDate) {
        ExamDateDialog(user.examDate, onDismiss = { showDate = false }) {
            vm.setExamDate(it)
            showDate = false
        }
    }
}

@Composable
private fun ToolTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.width(156.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
