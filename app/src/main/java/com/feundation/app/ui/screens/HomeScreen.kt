package com.feundation.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.QuestionSource
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.SavedQuiz
import com.feundation.app.data.Srs
import com.feundation.app.data.day
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.CardGrid
import com.feundation.app.ui.components.CardLabel
import com.feundation.app.ui.components.ConfirmDialog
import com.feundation.app.ui.components.ExamDateDialog
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TopicBadge
import com.feundation.app.ui.components.formatDay
import com.feundation.app.ui.components.formatDuration
import com.feundation.app.ui.components.pct
import com.feundation.app.ui.expressive.Badge
import com.feundation.app.ui.expressive.ShapeBadge
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.blockShape
import com.feundation.app.ui.resumeQuiz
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

    AppPage(
        "FEundation",
        subtitle = greeting,
        actions = {
            IconButton(onClick = { nav.navigate(Routes.SEARCH) }) { Icon(Icons.Outlined.Search, contentDescription = "Search") }
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
        },
    ) { pad ->
        CardGrid(pad, first = {
            // The two latest; Practice has them all.
            user.unfinished.take(2).forEach { quiz ->
                item(key = "unfinished-${quiz.id}") { UnfinishedCard(vm, nav, quiz) }
            }
            // Exam countdown + readiness
            item {
                AppCard(Modifier.arriving(0), MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val exam = user.examDate
                            if (exam != null) {
                                val days = exam - t
                                if (days > 0) Text("$days", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                                else Text(if (days == 0L) "Exam day!" else "Exam passed", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text((if (days == 1L) "day until the FE" else if (days > 0) "days until the FE" else "The FE") + " · ${formatDay(exam, "MMM d")}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                val onCard = MaterialTheme.colorScheme.onPrimaryContainer
                                OutlinedButton(onClick = { showDate = true }, border = BorderStroke(1.dp, onCard.copy(alpha = 0.5f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = onCard)) { Text("Change date") }
                            } else {
                                Text("Set your exam date", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Unlocks a countdown and a week-by-week study plan.", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { showDate = true }) {
                                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Pick date")
                                }
                            }
                        }
                        ProgressRing(readiness.toFloat(), size = 120.dp, stroke = 12.dp) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(pct(readiness), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("ready", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            // Today
            item {
                AppCard(Modifier.arriving(1)) {
                    Column(Modifier.padding(20.dp)) {
                        CardLabel("Today", Icons.Outlined.Today) {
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
                                Text("${log.answered} / ${user.dailyGoal} questions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                AppCard(Modifier.arriving(2)) {
                    Column(Modifier.padding(20.dp)) {
                        CardLabel("Daily challenge", Icons.Outlined.Lightbulb) {
                            if (log.dailyDone) Icon(Icons.Outlined.CheckCircle, contentDescription = "Done today", tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        RichText(dq.stem, style = MaterialTheme.typography.titleMedium, maxLines = 3)
                        Text(topic?.title.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { nav.startQuiz(vm, "Daily challenge", "daily", QuizMode.PRACTICE, listOf(dq)) }) {
                            Text(if (log.dailyDone) "Try again" else "Solve it")
                        }
                    }
                }
            }
        }, second = {
            // Focus next
            item {
                val focus = progress.sortedByDescending { it.priority }.take(3)
                AppCard(Modifier.arriving(3)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CardLabel("Focus next", Icons.Outlined.TrackChanges)
                        Text("Highest exam weight × lowest mastery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        focus.forEach { p ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                TopicBadge(p.topic.id, p.topic.number, size = 48.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(p.topic.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    MasteryBar(p.mastery, Modifier.padding(top = 6.dp), label = "${pct(p.mastery)} mastered · ${p.topic.minQ}–${p.topic.maxQ} on the exam")
                                }
                                FilledTonalIconButton(onClick = {
                                    val qs = QuizEngine.pick(p.topic.questions, 10, user, QuestionSource.ALL)
                                    nav.startQuiz(vm, p.topic.short, "topic", QuizMode.PRACTICE, qs)
                                }) { Icon(Icons.Outlined.PlayArrow, contentDescription = "Practice ${p.topic.title}") }
                            }
                        }
                    }
                }
            }
            // Mock exams
            item {
                AppCard(Modifier.arriving(4)) {
                    Column(Modifier.padding(20.dp)) {
                        CardLabel("Mock exam", Icons.Outlined.Timer)
                        Spacer(Modifier.height(8.dp))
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
            item(span = StaggeredGridItemSpan.FullLine) {
                SectionHeader("Study tools")
            }
            item(span = StaggeredGridItemSpan.FullLine) {
                val missed = Analytics.missedIds(user, content).size
                ToolBlock(
                    listOf(
                        Tool("Formula sheet", Icons.Outlined.Functions) { nav.navigate(Routes.FORMULAS) },
                        Tool("Calculators", Icons.Outlined.Calculate) { nav.navigate(Routes.TOOLS) },
                        Tool("Focus timer", Icons.Outlined.Timer) { nav.navigate(Routes.FOCUS) },
                        Tool("Study plan", Icons.AutoMirrored.Outlined.EventNote) { nav.navigate(Routes.PLAN) },
                        Tool("Exam guide", Icons.AutoMirrored.Outlined.MenuBook) { nav.navigate(Routes.GUIDE) },
                        Tool("Mistakes ($missed)", Icons.Outlined.ErrorOutline) { nav.navigate(Routes.questions("mistakes")) },
                        Tool("Saved (${user.bookmarks.size})", Icons.Outlined.Bookmark) { nav.navigate(Routes.questions("bookmarks")) },
                        Tool("Flashcards", Icons.Outlined.Style) { nav.navigate(Routes.CARDS) },
                    ),
                )
            }
        })
    }

    if (showDate) {
        ExamDateDialog(user.examDate, onDismiss = { showDate = false }) {
            vm.setExamDate(it)
            showDate = false
        }
    }
}

/** A quiz that was put aside, to go on with or to throw away. */
@Composable
internal fun UnfinishedCard(vm: AppViewModel, nav: NavController, quiz: SavedQuiz) {
    var asking by rememberSaveable(quiz.id) { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    AppCard(Modifier.arriving(0), scheme.tertiaryContainer) {
        Column(Modifier.padding(20.dp)) {
            Text("Pick up where you left off", style = MaterialTheme.typography.labelLarge)
            Text(quiz.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "${quiz.answered} of ${quiz.questions.size} answered" + (quiz.remainingMs?.let { " · ${formatDuration(it)} left" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { nav.resumeQuiz(vm, quiz) }, colors = ButtonDefaults.buttonColors(scheme.tertiary, scheme.onTertiary)) { Text("Continue") }
                TextButton(onClick = { asking = true }, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onTertiaryContainer)) { Text("Discard") }
            }
        }
    }
    if (asking) ConfirmDialog(
        title = "Discard ${quiz.title}?",
        body = "Its ${quiz.answered} answers are thrown away. This cannot be undone.",
        confirm = "Discard",
        onDismiss = { asking = false },
        onConfirm = { asking = false; vm.dropSaved(quiz) },
    )
}

private class Tool(val label: String, val icon: ImageVector, val open: () -> Unit)

/** The tools as one block of tiles, two to a row or four where there is room. */
@Composable
private fun ToolBlock(tools: List<Tool>) = BoxWithConstraints {
    val rows = tools.chunked(if (maxWidth >= 560.dp) 4 else 2)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEachIndexed { c, tool -> ToolTile(tool, blockShape(r, rows.size, c, row.size), Modifier.weight(1f)) }
            }
        }
    }
}

/** A tile whose badge changes shape while it is pressed. */
@Composable
private fun ToolTile(tool: Tool, shape: Shape, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Surface(tool.open, modifier, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, interactionSource = interaction) {
        Column(Modifier.padding(16.dp)) {
            ShapeBadge(tool.icon, Badge.COOKIE, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, size = 44.dp, active = pressed)
            Spacer(Modifier.height(10.dp))
            Text(tool.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
