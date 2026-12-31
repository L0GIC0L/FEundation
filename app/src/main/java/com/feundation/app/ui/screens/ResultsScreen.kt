package com.feundation.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.QuizResult
import com.feundation.app.data.UserData
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.ProgressRing
import com.feundation.app.ui.components.ReviewQuestionCard
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.components.formatDuration
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.leave
import com.feundation.app.ui.startQuiz
import com.feundation.app.ui.theme.FeColors

@Composable
fun ResultsScreen(vm: AppViewModel, nav: NavController) {
    val result by vm.result.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    // What it showed stays while the screen leaves.
    var last by remember { mutableStateOf(result) }
    if (result != null) last = result
    if (result == null) LaunchedEffect(Unit) { nav.leave(Routes.RESULTS) }
    val r = last ?: return
    val done: () -> Unit = {
        vm.clearResult()
        nav.leave(Routes.RESULTS)
    }
    BackHandler { done() }
    AppPage("Results", onBack = done) { pad ->
        TwoPane(
            modifier = Modifier.padding(pad),
            firstFraction = 0.4f,
            first = { LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { summary(vm, nav, r) } },
            second = { LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { review(vm, r, user) } },
            single = {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary(vm, nav, r)
                    review(vm, r, user)
                }
            },
        )
    }
}

/** What the exam gives for a question, rounded: 320 minutes for 110. */

private fun LazyListScope.summary(vm: AppViewModel, nav: NavController, r: QuizResult) {
    item {
        val ext = FeColors.extended
        val good = r.percent >= 70
        AppCard(
            Modifier.arriving(0),
            if (good) ext.successContainer else MaterialTheme.colorScheme.secondaryContainer,
            if (good) ext.onSuccessContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(r.percent / 100f, size = 112.dp, stroke = 12.dp, color = if (good) ext.success else MaterialTheme.colorScheme.primary) {
                    Text("${r.percent}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(r.session.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${r.score} of ${r.total} correct", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${formatDuration(r.durationMs)} · ${formatDuration(r.durationMs / maxOf(1, r.total))} per question",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        if (good) "Solid. Keep the streak going." else "Re-work the misses below — that's where the points are.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    val slow = r.session.slowerThan(QuizEngine.PACE_MS)
                    if (r.session.paceMs != null || r.session.mode == QuizMode.TEST && slow > 0) Text(
                        when (slow) {
                            0 -> "Every question within the exam's 3 minutes."
                            1 -> "1 question took longer than the exam's 3 minutes."
                            else -> "$slow questions took longer than the exam's 3 minutes."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
    item {
        val missed = r.session.questions.filterIndexed { i, _ -> !r.correct[i] }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { nav.startQuiz(vm, "Retry missed", "review", QuizMode.PRACTICE, missed.shuffled()) },
                enabled = missed.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) { Text("Retry ${missed.size} missed", maxLines = 1) }
            FilledTonalButton(onClick = {
                vm.clearResult()
                nav.leave(Routes.RESULTS)
            }, modifier = Modifier.weight(1f)) { Text("Done") }
        }
    }
    val byTopic = r.session.questions.indices.groupBy { r.session.questions[it].topicId }
    if (byTopic.size > 1) {
        item { SectionHeader("By knowledge area") }
        byTopic.forEach { (topicId, idx) ->
            item(key = "t-$topicId") {
                val content = LocalContent.current
                val ok = idx.count { r.correct[it] }
                Column {
                    Row {
                        Text(content.topic(topicId)?.title.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("$ok/${idx.size}", style = MaterialTheme.typography.labelLarge)
                    }
                    MasteryBar(ok.toDouble() / idx.size, Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    item { Spacer(Modifier.height(8.dp)) }
}

private fun LazyListScope.review(vm: AppViewModel, r: QuizResult, user: UserData) {
    item {
        var onlyMissed by rememberSaveable { mutableStateOf(false) }
        Column {
            SectionHeader("Review answers")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !onlyMissed, onClick = { onlyMissed = false }, label = { Text("All ${r.total}") })
                FilterChip(selected = onlyMissed, onClick = { onlyMissed = true }, label = { Text("Missed ${r.total - r.score}") })
            }
            Spacer(Modifier.height(8.dp))
            val content = LocalContent.current
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                r.session.questions.forEachIndexed { i, q ->
                    if (onlyMissed && r.correct[i]) return@forEachIndexed
                    ReviewQuestionCard(
                        q = q,
                        topicLabel = "${i + 1}. ${content.topic(q.topicId)?.short.orEmpty()}" +
                            (r.session.timeSpent[i]?.let { " · ${formatDuration(it)}" } ?: "") + if (i in r.session.flagged) " · flagged" else "",
                        answer = r.session.answers[i],
                        order = r.session.choiceOrder[i],
                        correct = r.correct[i],
                        bookmarked = q.id in user.bookmarks,
                        onBookmark = { vm.toggleBookmark(q.id) },
                        startExpanded = !r.correct[i] && r.total <= 3,
                    )
                }
            }
        }
    }
}
