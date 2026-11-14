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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.QuestionSource
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.UserData
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.components.formatDuration
import com.feundation.app.ui.startQuiz
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun PracticeScreen(vm: AppViewModel, nav: NavController) {
    val user by vm.user.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("Practice") }) }) { pad ->
        TwoPane(
            modifier = Modifier.padding(pad),
            firstFraction = 0.5f,
            first = {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    builder(vm, nav, user)
                }
            },
            second = {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    extras(vm, nav, user)
                }
            },
            single = {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    builder(vm, nav, user)
                    extras(vm, nav, user)
                }
            },
        )
    }
}

private fun LazyListScope.builder(vm: AppViewModel, nav: NavController, user: UserData) {
    item { BuilderCard(vm, nav, user) }
}

@Composable
private fun BuilderCard(vm: AppViewModel, nav: NavController, user: UserData) {
    val content = LocalContent.current
    var mode by rememberSaveable { mutableStateOf(QuizMode.PRACTICE) }
    var source by rememberSaveable { mutableStateOf(QuestionSource.ALL) }
    var count by rememberSaveable { mutableFloatStateOf(15f) }
    var chosen by rememberSaveable { mutableStateOf(content.topics.map { it.id }.toSet()) }
    val pool = content.allQuestions.filter { it.topicId in chosen }
    val available = when (source) {
        QuestionSource.ALL -> pool.size
        QuestionSource.UNSEEN -> pool.count { user.questionStats[it.id] == null }
        QuestionSource.MISSED -> pool.count { user.questionStats[it.id]?.lastCorrect == false }
        QuestionSource.BOOKMARKED -> pool.count { it.id in user.bookmarks }
    }
    val n = minOf(count.roundToInt(), available)

    OutlinedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Build a quiz", style = MaterialTheme.typography.titleLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = mode == QuizMode.PRACTICE, onClick = { mode = QuizMode.PRACTICE }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Practice") }
                SegmentedButton(selected = mode == QuizMode.TEST, onClick = { mode = QuizMode.TEST }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Timed test") }
            }
            Text(
                if (mode == QuizMode.PRACTICE) "Instant feedback and an explanation after each question."
                else "Exam conditions: 3 min per question, no feedback until you submit.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Questions from", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                QuestionSource.entries.forEachIndexed { i, s ->
                    SegmentedButton(selected = source == s, onClick = { source = s }, shape = SegmentedButtonDefaults.itemShape(i, QuestionSource.entries.size)) {
                        Text(s.label, maxLines = 1)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Topics (${chosen.size}/17)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { chosen = content.topics.map { it.id }.toSet() }) { Text("All") }
                TextButton(onClick = { chosen = emptySet() }) { Text("None") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                content.topics.forEach { t ->
                    FilterChip(
                        selected = t.id in chosen,
                        onClick = { chosen = if (t.id in chosen) chosen - t.id else chosen + t.id },
                        label = { Text(t.short) },
                    )
                }
            }
            Text("Questions: ${count.roundToInt()}", style = MaterialTheme.typography.labelLarge)
            Slider(value = count, onValueChange = { count = it }, valueRange = 5f..60f, steps = 10)
            Button(
                onClick = {
                    val qs = QuizEngine.pick(pool, n, user, source)
                    val title = if (mode == QuizMode.PRACTICE) "Practice" else "Timed test"
                    nav.startQuiz(vm, title, if (mode == QuizMode.PRACTICE) "quiz" else "test", mode, qs, if (mode == QuizMode.TEST) qs.size * 3 * 60_000L else null)
                },
                enabled = n > 0,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (n > 0) "Start $n questions" else "No questions match") }
        }
    }
}

private fun LazyListScope.extras(vm: AppViewModel, nav: NavController, user: UserData) {
    item {
        val content = LocalContent.current
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Column(Modifier.padding(16.dp).fillMaxWidth()) {
                Text("Mock exam", style = MaterialTheme.typography.titleLarge)
                Text("Spec-weighted across all 17 areas, timed like the real thing.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nav.startQuiz(vm, "Full mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 110), 320 * 60_000L) }, modifier = Modifier.weight(1f)) {
                        Text("110 · 5h 20m")
                    }
                    FilledTonalButton(onClick = { nav.startQuiz(vm, "Half mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 55), 160 * 60_000L) }, modifier = Modifier.weight(1f)) {
                        Text("55 · 2h 40m")
                    }
                }
            }
        }
    }
    item {
        val content = LocalContent.current
        val missed = Analytics.missedIds(user, content)
        OutlinedCard {
            ListItem(
                headlineContent = { Text("Mistakes") },
                supportingContent = { Text("${missed.size} questions you last answered wrong") },
                leadingContent = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null) },
                trailingContent = {
                    FilledTonalButton(onClick = {
                        nav.startQuiz(vm, "Mistakes", "review", QuizMode.PRACTICE, missed.take(30).mapNotNull { content.questionsById[it] }.shuffled())
                    }, enabled = missed.isNotEmpty()) { Text("Retry") }
                },
                modifier = Modifier.padding(vertical = 4.dp),
            )
            TextButton(onClick = { nav.navigate(Routes.questions("mistakes")) }, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) { Text("Review list") }
        }
    }
    item {
        val content = LocalContent.current
        val saved = user.bookmarks.mapNotNull { content.questionsById[it] }
        OutlinedCard {
            ListItem(
                headlineContent = { Text("Saved questions") },
                supportingContent = { Text("${saved.size} bookmarked") },
                leadingContent = { Icon(Icons.Outlined.Bookmark, contentDescription = null) },
                trailingContent = {
                    FilledTonalButton(onClick = { nav.startQuiz(vm, "Saved", "review", QuizMode.PRACTICE, saved.shuffled()) }, enabled = saved.isNotEmpty()) { Text("Practice") }
                },
                modifier = Modifier.padding(vertical = 4.dp),
            )
            TextButton(onClick = { nav.navigate(Routes.questions("bookmarks")) }, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) { Text("Review list") }
        }
    }
    item { SectionHeader("History") }
    val recent = user.sessions.takeLast(25).reversed()
    if (recent.isEmpty()) {
        item {
            Text("Finished quizzes and mock exams will appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items(recent) { s ->
        val pctScore = if (s.total == 0) 0 else (100.0 * s.correct / s.total).roundToInt()
        ListItem(
            headlineContent = { Text("${s.title} · $pctScore%") },
            supportingContent = {
                Text("${s.correct}/${s.total} correct · ${formatDuration(s.durationMs)} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(s.at))}")
            },
            leadingContent = { Icon(Icons.Outlined.History, contentDescription = null) },
        )
    }
}
