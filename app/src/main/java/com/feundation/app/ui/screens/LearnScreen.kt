package com.feundation.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.feundation.app.data.Srs
import com.feundation.app.data.Topic
import com.feundation.app.data.UserData
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.EmptyState
import com.feundation.app.ui.components.MasteryBar
import com.feundation.app.ui.components.Pill
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.TopicBadge
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.components.clickableRounded
import com.feundation.app.ui.components.pct
import com.feundation.app.ui.expressive.TabPages
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.pressedStackShape
import com.feundation.app.ui.startQuiz

@Composable
fun LearnScreen(vm: AppViewModel, nav: NavController) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(content.topics.first().id) }
    TwoPane(
        first = {
            AppPage("Learn") { pad ->
                TopicList(user, Modifier.padding(pad), selectedId = selected) { selected = it }
            }
        },
        second = {
            val topic = content.topic(selected) ?: content.topics.first()
            AppPage(topic.title) { pad ->
                TopicDetail(vm, nav, topic, user, Modifier.padding(pad))
            }
        },
        single = {
            AppPage("Learn") { pad ->
                TopicList(user, Modifier.padding(pad), selectedId = null) { nav.navigate(Routes.topic(it)) }
            }
        },
    )
}

@Composable
fun TopicDetailScreen(vm: AppViewModel, nav: NavController, topicId: String) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    val topic = content.topic(topicId) ?: return
    AppPage(topic.title, onBack = { nav.popBackStack() }) { pad ->
        TopicDetail(vm, nav, topic, user, Modifier.padding(pad))
    }
}

@Composable
private fun TopicList(user: UserData, modifier: Modifier, selectedId: String?, onSelect: (String) -> Unit) {
    val content = LocalContent.current
    val t = today()
    val progress = remember(user, content) { Analytics.allProgress(content, user, t) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item {
            Text(
                "17 knowledge areas · NCEES FE Electrical and Computer spec",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        itemsIndexed(progress, key = { _, p -> p.topic.id }) { i, p ->
            val isSel = p.topic.id == selectedId
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scheme = MaterialTheme.colorScheme
            val container by animateColorAsState(if (isSel) scheme.secondaryContainer else scheme.surfaceContainer, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "topic")
            Surface(
                onClick = { onSelect(p.topic.id) },
                interactionSource = interaction,
                shape = pressedStackShape(i, progress.size, pressed),
                color = container,
                // Only the first screenful rises, so that a scroll never meets blank rows.
                modifier = Modifier.fillMaxWidth().then(if (i < 10) Modifier.arriving(i) else Modifier),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TopicBadge(p.topic.id, p.topic.number, 48.dp, if (isSel) scheme.surface else scheme.secondaryContainer, active = isSel || pressed)
                    Column(Modifier.weight(1f)) {
                        Text("${p.topic.number}. ${p.topic.title}", style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        MasteryBar(p.mastery, Modifier.padding(top = 6.dp), label = "${p.topic.minQ}–${p.topic.maxQ} questions · ${pct(p.mastery)} mastered" + if (p.cardsDue > 0) " · ${p.cardsDue} cards due" else "")
                    }
                    if (p.topic.id in user.topicsRead) Icon(Icons.Outlined.CheckCircle, contentDescription = "Notes reviewed", tint = scheme.primary)
                }
            }
        }
    }
}

private val detailTabs = listOf("Notes", "Formulas", "Flashcards", "Practice")

@Composable
fun TopicDetail(vm: AppViewModel, nav: NavController, topic: Topic, user: UserData, modifier: Modifier = Modifier) {
    var tab by rememberSaveable(topic.id) { mutableIntStateOf(0) }
    val t = today()
    val progress = remember(user, topic) { Analytics.topicProgress(topic, user, t) }
    Column(modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 16.dp) {
            detailTabs.forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        TabPages(tab) { shown -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (shown) {
                0 -> {
                    item { TopicHeader(vm, topic, user, progress.mastery) }
                    items(topic.notes) { section ->
                        AppCard {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(section.h, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                section.p.forEach { point ->
                                    Row {
                                        Text("•", modifier = Modifier.width(16.dp), style = MaterialTheme.typography.bodyMedium)
                                        RichText(point, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        val read = topic.id in user.topicsRead
                        val toggle = { vm.update { u -> u.copy(topicsRead = if (read) u.topicsRead - topic.id else u.topicsRead + topic.id) } }
                        if (read) OutlinedButton(onClick = toggle, modifier = Modifier.fillMaxWidth()) { Text("Reviewed ✓ — tap to unmark") }
                        else Button(onClick = toggle, modifier = Modifier.fillMaxWidth()) { Text("Mark notes as reviewed") }
                    }
                }
                1 -> {
                    items(topic.formulas) { f -> FormulaCard(f, null) }
                }
                2 -> {
                    item {
                        AppCard {
                            Column(Modifier.padding(20.dp).fillMaxWidth()) {
                                Text("${topic.cards.size} cards", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("${progress.cardsDue} due · ${progress.cardsNew} new", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val queue = Srs.buildQueue(topic.cards, user, t)
                                    Button(
                                        onClick = { vm.startCards(topic.short, queue); nav.navigate(Routes.CARD_SESSION) },
                                        enabled = queue.isNotEmpty(),
                                    ) { Text(if (queue.isEmpty()) "All caught up" else "Study ${queue.size}") }
                                    FilledTonalButton(onClick = { vm.startCards("${topic.short} · cram", topic.cards.shuffled()); nav.navigate(Routes.CARD_SESSION) }) {
                                        Text("Cram all")
                                    }
                                }
                            }
                        }
                    }
                    items(topic.cards, key = { it.id }) { c ->
                        AppCard {
                            Column(Modifier.padding(20.dp)) {
                                RichText(c.front, style = MaterialTheme.typography.titleSmall)
                                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                RichText(c.back, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    item {
                        val missed = topic.questions.filter { user.questionStats[it.id]?.lastCorrect == false }
                        AppCard {
                            Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${topic.questions.size} practice questions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${progress.attempted} attempted · ${progress.accuracy?.let { pct(it) } ?: "—"} accuracy · ${pct(progress.mastery)} mastered",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Button(onClick = {
                                    nav.startQuiz(vm, topic.short, "topic", QuizMode.PRACTICE, QuizEngine.pick(topic.questions, 10, user, QuestionSource.ALL))
                                }, modifier = Modifier.fillMaxWidth()) { Text("Practice 10 (instant feedback)") }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(onClick = {
                                        nav.startQuiz(vm, "${topic.short} · all", "topic", QuizMode.PRACTICE, topic.questions.shuffled())
                                    }, modifier = Modifier.weight(1f)) { Text("All ${topic.questions.size}") }
                                    FilledTonalButton(onClick = {
                                        val qs = QuizEngine.pick(topic.questions, 10, user, QuestionSource.ALL)
                                        nav.startQuiz(vm, "${topic.short} · timed", "test", QuizMode.TEST, qs, qs.size * 3 * 60_000L)
                                    }, modifier = Modifier.weight(1f)) { Text("Timed 10") }
                                }
                                if (missed.isNotEmpty()) {
                                    OutlinedButton(onClick = {
                                        nav.startQuiz(vm, "${topic.short} · missed", "review", QuizMode.PRACTICE, missed.shuffled())
                                    }, modifier = Modifier.fillMaxWidth()) { Text("Retry ${missed.size} missed") }
                                }
                            }
                        }
                    }
                    item { Text("By subtopic", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                    items(Analytics.subtopics(topic, user)) { s ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text("${s.lastCorrect}/${s.total}", style = MaterialTheme.typography.labelLarge)
                            }
                            MasteryBar(if (s.total == 0) 0.0 else s.lastCorrect.toDouble() / s.total, Modifier.padding(top = 4.dp))
                            if (s.total > 0) {
                                Text(
                                    "Practice this subtopic",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp).clickableRounded {
                                        nav.startQuiz(vm, s.name, "topic", QuizMode.PRACTICE, topic.questions.filter { it.subtopic == s.name }.shuffled())
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } }
    }
}

@Composable
private fun TopicHeader(vm: AppViewModel, topic: Topic, user: UserData, mastery: Double) {
    val content = LocalContent.current
    val share = topic.weight / content.totalWeight
    AppCard(container = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("${topic.minQ}–${topic.maxQ} questions")
                Pill("≈${pct(share)} of exam")
            }
            Text(topic.summary, style = MaterialTheme.typography.bodyMedium)
            MasteryBar(mastery, label = "${pct(mastery)} of questions answered correctly on last attempt")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Confidence", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                val current = user.confidence[topic.id] ?: 0
                (1..5).forEach { level ->
                    IconButton(onClick = { vm.update { u -> u.copy(confidence = u.confidence + (topic.id to if (current == level) 0 else level)) } }) {
                        Icon(
                            if (level <= current) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Confidence $level of 5",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoTopicSelected() {
    EmptyState(Icons.Outlined.School, "Pick a topic", "Notes, formulas, flashcards and practice for each knowledge area.")
}
