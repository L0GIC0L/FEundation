package com.feundation.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.feundation.app.data.SessionRecord
import com.feundation.app.data.UserData
import com.feundation.app.data.Question
import com.feundation.app.data.SlowSpot
import com.feundation.app.data.WeakSpot
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.CardLabel
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.components.formatDuration
import com.feundation.app.ui.expressive.Badge
import com.feundation.app.ui.expressive.ConnectedChoice
import com.feundation.app.ui.expressive.ShapeBadge
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.stackShape
import com.feundation.app.ui.motion.decorativeMotion
import com.feundation.app.ui.startQuiz
import com.feundation.app.ui.theme.corner
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun PracticeScreen(vm: AppViewModel, nav: NavController) {
    val user by vm.user.collectAsStateWithLifecycle()
    AppPage("Practice") { pad ->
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
    items(user.unfinished, key = { it.id }) { UnfinishedCard(vm, nav, it) }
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

    AppCard(Modifier.arriving(0)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardLabel("Build a quiz", Icons.Outlined.Quiz)
            ConnectedChoice(listOf("Practice", "Timed test"), if (mode == QuizMode.PRACTICE) 0 else 1) { mode = if (it == 0) QuizMode.PRACTICE else QuizMode.TEST }
            Text(
                if (mode == QuizMode.PRACTICE) "Instant feedback and an explanation after each question."
                else "Exam conditions: 3 min per question, no feedback until you submit.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Questions from", style = MaterialTheme.typography.labelLarge)
            ConnectedChoice(QuestionSource.entries.map { it.label }, source.ordinal) { source = QuestionSource.entries[it] }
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

/** The subtopics that cost the most points, each with its own practice, and one quiz from all of them. */
@Composable
private fun WeakSpotsCard(vm: AppViewModel, nav: NavController, user: UserData, spots: List<WeakSpot>) {
    val scheme = MaterialTheme.colorScheme
    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardLabel("Weak spots", Icons.Outlined.TrackChanges)
            Text("Where wrong answers cost you the most on the exam.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            for (spot in spots) {
                Row(
                    Modifier.fillMaxWidth().clip(corner(12.dp)).clickable(onClickLabel = "Practice ${spot.subtopic}") {
                        nav.startQuiz(vm, spot.subtopic, "topic", QuizMode.PRACTICE, QuizEngine.pick(spot.questions, 10, user, QuestionSource.ALL))
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(spot.subtopic, style = MaterialTheme.typography.titleSmall)
                        Text(spot.topic.title, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Text("${spot.right} of ${spot.attempted} right", style = MaterialTheme.typography.labelLarge)
                }
            }
            Button(
                onClick = { nav.startQuiz(vm, "Weak spots", "review", QuizMode.PRACTICE, QuizEngine.pick(spots.flatMap { it.questions }, 10, user, QuestionSource.ALL)) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) { Text("Practice weak spots") }
        }
    }
}

/** What is right but too slow for the exam, with practice that shows a clock for each question. */
@Composable
private fun PaceCard(vm: AppViewModel, nav: NavController, user: UserData, spots: List<SlowSpot>) {
    val scheme = MaterialTheme.colorScheme
    fun start(title: String, questions: List<Question>) =
        nav.startQuiz(vm, title, "review", QuizMode.PRACTICE, QuizEngine.pick(questions, 5, user, QuestionSource.ALL), paceMs = QuizEngine.PACE_MS)
    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardLabel("Pace", Icons.Outlined.Timer)
            Text("Right, but slower than the exam's 3 minutes a question.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            for (spot in spots) {
                Row(
                    Modifier.fillMaxWidth().clip(corner(12.dp)).clickable(onClickLabel = "Train pace in ${spot.subtopic}") { start(spot.subtopic, spot.questions) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(spot.subtopic, style = MaterialTheme.typography.titleSmall)
                        Text(spot.topic.title, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Text("${formatDuration(spot.averageMs)} each", style = MaterialTheme.typography.labelLarge)
                }
            }
            Button(onClick = { start("Pace", spots.flatMap { it.questions }) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Five against the clock") }
        }
    }
}

private fun LazyListScope.extras(vm: AppViewModel, nav: NavController, user: UserData) {
    item(key = "weak") {
        val content = LocalContent.current
        val weak = remember(user.questionStats, content) { Analytics.weakSpots(content, user) }
        val slow = remember(user.questionStats, content) { Analytics.slowSpots(content, user) }
        // One item for both, as an empty one still gets its gap.
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (weak.isNotEmpty()) WeakSpotsCard(vm, nav, user, weak)
            if (slow.isNotEmpty()) PaceCard(vm, nav, user, slow)
        }
    }
    item {
        val content = LocalContent.current
        val scheme = MaterialTheme.colorScheme
        AppCard(Modifier.arriving(1), scheme.tertiaryContainer) {
            Column(Modifier.padding(20.dp).fillMaxWidth()) {
                Text("Mock exam", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Spec-weighted across all 17 areas, timed like the real thing.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nav.startQuiz(vm, "Full mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 110), 320 * 60_000L) }, colors = ButtonDefaults.buttonColors(scheme.tertiary, scheme.onTertiary), modifier = Modifier.weight(1f)) {
                        Text("110 · 5h 20m")
                    }
                    OutlinedButton(
                        onClick = { nav.startQuiz(vm, "Half mock exam", "mock", QuizMode.TEST, QuizEngine.mockExam(content, user, 55), 160 * 60_000L) },
                        border = BorderStroke(1.dp, scheme.onTertiaryContainer.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.onTertiaryContainer),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("55 · 2h 40m")
                    }
                }
            }
        }
    }
    item {
        val content = LocalContent.current
        val missed = Analytics.missedIds(user, content)
        val saved = user.bookmarks.mapNotNull { content.questionsById[it] }
        Column(Modifier.arriving(2), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            QuestionPile(
                "Mistakes", "${missed.size} last answered wrong", Icons.Outlined.ErrorOutline, stackShape(0, 2), "Retry", missed.isNotEmpty(),
                onList = { nav.navigate(Routes.questions("mistakes")) },
                onStart = { nav.startQuiz(vm, "Mistakes", "review", QuizMode.PRACTICE, missed.take(30).mapNotNull { content.questionsById[it] }.shuffled()) },
            )
            QuestionPile(
                "Saved questions", "${saved.size} bookmarked", Icons.Outlined.Bookmark, stackShape(1, 2), "Practice", saved.isNotEmpty(),
                onList = { nav.navigate(Routes.questions("bookmarks")) },
                onStart = { nav.startQuiz(vm, "Saved", "review", QuizMode.PRACTICE, saved.shuffled()) },
            )
        }
    }
    item { SectionHeader("History") }
    val recent = user.sessions.takeLast(25).reversed()
    if (recent.isEmpty()) {
        item {
            Text("Finished quizzes and mock exams will appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    item {
        val content = LocalContent.current
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            recent.forEachIndexed { i, s -> key(s.at) { SessionRow(s, stackShape(i, recent.size)) { id -> content.topic(id)?.title } } }
        }
    }
}

/** Questions set aside, to [onList] through or [onStart] on. */
@Composable
private fun QuestionPile(title: String, supporting: String, icon: ImageVector, shape: Shape, action: String, any: Boolean, onList: () -> Unit, onStart: () -> Unit) = AppCard(shape = shape) {
    Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ShapeBadge(icon, Badge.COOKIE, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(Modifier.padding(start = 76.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onStart, enabled = any) { Text(action) }
        TextButton(onClick = onList) { Text("Review list") }
    }
}

/** A finished quiz with its score. Tapped, it shows how each knowledge area went, the weakest first. */
@Composable
private fun SessionRow(s: SessionRecord, shape: Shape, title: (String) -> String?) {
    var open by rememberSaveable { mutableStateOf(false) }
    val grows = if (decorativeMotion()) Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()) else Modifier
    AppCard(grows, shape = shape, onClick = { open = !open }) {
        SessionLine(s)
        if (open) Column(Modifier.padding(start = 76.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${formatDuration(s.durationMs / maxOf(1, s.total))} per question", style = MaterialTheme.typography.bodyMedium)
            s.topics.entries.sortedBy { (_, score) -> score.correct.toDouble() / maxOf(1, score.total) }.forEach { (id, score) ->
                Column {
                    Row {
                        Text(title(id) ?: id, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${score.correct}/${score.total}", style = MaterialTheme.typography.labelLarge)
                    }
                    MasteryBar(score.correct.toDouble() / maxOf(1, score.total), Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SessionLine(s: SessionRecord) {
    val score = if (s.total == 0) 0 else (100.0 * s.correct / s.total).roundToInt()
    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ProgressRing(score / 100f, size = 48.dp, stroke = 4.dp, fills = false) { Text("$score%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
        Column(Modifier.weight(1f)) {
            Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${s.correct}/${s.total} correct · ${formatDuration(s.durationMs)} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(s.at))}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
