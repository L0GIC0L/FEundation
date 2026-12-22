package com.feundation.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.ContentLibrary
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.BackTopBar
import com.feundation.app.ui.components.EmptyState
import com.feundation.app.ui.components.ReviewQuestionCard
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.clickableRounded
import com.feundation.app.ui.components.plainText
import com.feundation.app.ui.startQuiz
import com.feundation.app.data.QuizMode
import androidx.compose.material3.Button
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.BookmarkBorder

private sealed interface Hit {
    data class Note(val topicId: String, val heading: String, val text: String) : Hit
    data class FormulaHit(val topicId: String, val f: com.feundation.app.data.Formula) : Hit
    data class Card(val topicId: String, val front: String, val back: String) : Hit
    data class QuestionHit(val id: String) : Hit
}

private fun search(content: ContentLibrary, query: String): List<Hit> {
    val needle = query.trim().lowercase()
    if (needle.length < 2) return emptyList()
    fun has(s: String) = needle in plainText(s).lowercase()
    val hits = mutableListOf<Hit>()
    content.topics.forEach { t ->
        t.notes.forEach { sec -> sec.p.filter(::has).forEach { hits += Hit.Note(t.id, sec.h, it) } }
        t.formulas.filter { has(it.n) || has(it.f) || has(it.v) }.forEach { hits += Hit.FormulaHit(t.id, it) }
        t.cards.filter { has(it.front) || has(it.back) }.forEach { hits += Hit.Card(t.id, it.front, it.back) }
        t.questions.filter { has(it.stem) || has(it.explanation) || it.choices.any(::has) }.forEach { hits += Hit.QuestionHit(it.id) }
    }
    return hits.take(150)
}

@Composable
fun SearchScreen(vm: AppViewModel, nav: NavController) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val hits = remember(query) { search(content, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Scaffold(topBar = { BackTopBar("Search", onBack = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Clear, contentDescription = "Clear") } },
                placeholder = { Text("Notes, formulas, flashcards, questions…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
            if (query.trim().length >= 2 && hits.isEmpty()) {
                EmptyState(Icons.Outlined.Search, "No matches", "Try a different term, e.g. 'slip', 'Nyquist' or 'Thevenin'.")
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(hits) { hit ->
                    when (hit) {
                        is Hit.Note -> OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.clickableRounded { nav.navigate(Routes.topic(hit.topicId)) }.padding(14.dp)) {
                                Text("${content.topic(hit.topicId)?.short} · Notes · ${hit.heading}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                RichText(hit.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is Hit.FormulaHit -> FormulaCard(hit.f, "${content.topic(hit.topicId)?.short} · Formula")
                        is Hit.Card -> OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("${content.topic(hit.topicId)?.short} · Flashcard", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                RichText(hit.front, style = MaterialTheme.typography.titleSmall)
                                RichText(hit.back, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        is Hit.QuestionHit -> {
                            val q = content.questionsById.getValue(hit.id)
                            ReviewQuestionCard(
                                q = q,
                                topicLabel = "${content.topic(q.topicId)?.short} · Question",
                                answer = null,
                                order = q.choices.indices.toList(),
                                correct = null,
                                bookmarked = q.id in user.bookmarks,
                                onBookmark = { vm.toggleBookmark(q.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuestionListScreen(vm: AppViewModel, nav: NavController, kind: String) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    val mistakes = kind == "mistakes"
    val ids = if (mistakes) Analytics.missedIds(user, content) else user.bookmarks.toList()
    val questions = ids.mapNotNull { content.questionsById[it] }
    Scaffold(topBar = { BackTopBar(if (mistakes) "Mistakes" else "Saved questions", onBack = { nav.popBackStack() }) }) { pad ->
        if (questions.isEmpty()) {
            EmptyState(
                if (mistakes) Icons.Outlined.ErrorOutline else Icons.Outlined.BookmarkBorder,
                if (mistakes) "No mistakes to review" else "Nothing saved yet",
                if (mistakes) "Questions you answer incorrectly collect here until you get them right." else "Tap the bookmark on any question to save it here.",
                Modifier.padding(pad),
            )
        } else LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Button(onClick = {
                    nav.startQuiz(vm, if (mistakes) "Mistakes" else "Saved", "review", QuizMode.PRACTICE, questions.take(40).shuffled())
                }, modifier = Modifier.fillMaxWidth()) { Text("Practice ${minOf(40, questions.size)} now") }
            }
            item { SectionHeader("${questions.size} questions") }
            items(questions, key = { it.id }) { q ->
                ReviewQuestionCard(
                    q = q,
                    topicLabel = content.topic(q.topicId)?.title.orEmpty(),
                    answer = null,
                    order = q.choices.indices.toList(),
                    correct = if (mistakes) false else user.questionStats[q.id]?.lastCorrect,
                    bookmarked = q.id in user.bookmarks,
                    onBookmark = { vm.toggleBookmark(q.id) },
                )
            }
        }
    }
}
