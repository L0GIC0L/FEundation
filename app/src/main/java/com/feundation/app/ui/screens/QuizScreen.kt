package com.feundation.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Question
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.QuizSession
import com.feundation.app.data.Sketch
import com.feundation.app.data.UserData
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AnswerArea
import com.feundation.app.ui.components.CircuitView
import com.feundation.app.ui.components.ExplanationCard
import com.feundation.app.ui.components.Pill
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.Scratchpad
import com.feundation.app.ui.components.TabletopSplit
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.components.formatDuration
import com.feundation.app.ui.components.isWideWindow
import com.feundation.app.ui.components.plainText
import com.feundation.app.ui.components.rememberFoldState
import com.feundation.app.ui.expressive.TabPages
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.leave
import com.feundation.app.ui.theme.FeColors
import kotlinx.coroutines.delay

@Composable
fun QuizScreen(vm: AppViewModel, nav: NavController) {
    val session by vm.quiz.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    // The last question stays while the screen leaves.
    var last by remember { mutableStateOf(session) }
    if (session != null) last = session
    if (session == null) LaunchedEffect(Unit) { nav.leave(Routes.QUIZ) }
    val s = last ?: return
    val fold = rememberFoldState()
    val wide = isWideWindow()
    var showExit by rememberSaveable { mutableStateOf(false) }
    var showSubmit by rememberSaveable { mutableStateOf(false) }
    var showNavigator by rememberSaveable { mutableStateOf(false) }
    var showScratch by rememberSaveable { mutableStateOf(false) }
    var showReference by rememberSaveable { mutableStateOf(false) }

    fun finish() {
        if (vm.quiz.value == null) return
        if (vm.finishQuiz()) nav.navigate(Routes.RESULTS) { popUpTo(Routes.QUIZ) { inclusive = true } }
        else nav.leave(Routes.QUIZ)
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val elapsed = s.elapsed(now)
    val remaining = s.timeLimitMs?.let { it - elapsed }
    val timeUp = remaining != null && remaining <= 0
    LaunchedEffect(timeUp) { if (timeUp) finish() }

    BackHandler { showExit = true }

    val q = s.current
    val revealed = s.isRevealed(s.index)
    val sketch = vm.scratch[q.id]

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = { showExit = true }) { Icon(Icons.Outlined.Close, contentDescription = "End session") } },
                    title = {
                        Column {
                            Text("${s.index + 1} of ${s.questions.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(s.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    },
                    actions = {
                        val left = s.paceMs?.let { it - s.onCurrent(now) }
                        val timeText = when {
                            left != null -> if (left >= 0) formatDuration(left) else "+" + formatDuration(-left)
                            else -> formatDuration(remaining ?: elapsed)
                        }
                        val low = if (left != null) left < 0 else remaining != null && remaining < 5 * 60_000
                        Text(
                            timeText,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp).then(
                                if (left == null) Modifier
                                else Modifier.semantics { contentDescription = if (left >= 0) "$timeText left for this question" else "${timeText.drop(1)} over the time for this question" },
                            ),
                        )
                        if (!wide) {
                            IconButton(onClick = { showScratch = true }) { Icon(Icons.Outlined.Draw, contentDescription = "Scratchpad") }
                            IconButton(onClick = { showReference = true }) { Icon(Icons.Outlined.Functions, contentDescription = "Reference formulas") }
                        }
                        IconButton(onClick = { showNavigator = true }) { Icon(Icons.Outlined.GridView, contentDescription = "All questions") }
                    },
                )
                val gone by animateFloatAsState((s.index + 1f) / s.questions.size, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "quiz")
                LinearProgressIndicator(
                    progress = { gone.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        },
        bottomBar = {
            QuizControls(
                s = s,
                revealed = revealed,
                onPrev = vm::prev,
                onNext = vm::next,
                onCheck = vm::check,
                onSubmit = { showSubmit = true },
                onFinish = { finish() },
            )
        },
    ) { pad ->
        val header: @Composable (Int) -> Unit = { i ->
            val q = s.questions[i]
            QuestionHeader(
                s = s, i = i, q = q,
                bookmarked = q.id in user.bookmarks,
                onBookmark = { vm.toggleBookmark(q.id) },
                onFlag = vm::toggleFlag,
            )
        }
        val answers: @Composable (Int) -> Unit = { i ->
            val q = s.questions[i]
            val told = s.isRevealed(i)
            AnswerArea(
                q = q,
                order = s.choiceOrder[i],
                answer = s.answers[i],
                revealed = told,
                // A question on its way out takes no more answers.
                onChoose = { if (i == s.index) vm.choose(it) },
                onMatch = { choice, partner -> if (i == s.index) vm.match(choice, partner) },
                onText = { if (i == s.index) vm.setNumeric(it) },
                onSubmitText = { if (i == s.index && s.mode == QuizMode.PRACTICE) vm.check() },
            )
            if (told) {
                Spacer(Modifier.height(12.dp))
                key(i) { ExplanationCard(q, QuizEngine.isCorrect(q, s.answers[i]), Modifier.arriving(0)) }
            }
        }
        val content = Modifier.padding(pad)
        when {
            fold.isTabletop -> TabletopSplit(
                modifier = content,
                top = {
                    TabPages(s.index) { i ->
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            header(i)
                            Spacer(Modifier.height(12.dp))
                            RichText(s.questions[i].stem, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
                            s.questions[i].circuit?.let { CircuitView(it, Modifier.padding(top = 16.dp)) }
                        }
                    }
                },
                bottom = {
                    TabPages(s.index) { i -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { answers(i) } }
                },
            )
            else -> TwoPane(
                modifier = content,
                firstFraction = 0.5f,
                first = {
                    TabPages(s.index) { i ->
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            header(i)
                            Spacer(Modifier.height(12.dp))
                            RichText(s.questions[i].stem, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal))
                            s.questions[i].circuit?.let { CircuitView(it, Modifier.padding(top = 16.dp)) }
                            Spacer(Modifier.height(16.dp))
                            answers(i)
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                },
                second = { SidePanel(vm, q, user, sketch) },
            )
        }
    }

    if (showScratch && sketch != null) {
        Dialog(onDismissRequest = { showScratch = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        IconButton(onClick = { showScratch = false }) { Icon(Icons.Outlined.Close, contentDescription = "Close scratchpad") }
                        RichText(q.stem, style = MaterialTheme.typography.bodySmall, maxLines = 2, modifier = Modifier.weight(1f))
                    }
                    Scratchpad(sketch, Modifier.weight(1f))
                }
            }
        }
    }
    if (showReference) {
        ModalBottomSheet(onDismissRequest = { showReference = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
            ReferencePane(q.topicId, Modifier.fillMaxHeight(0.85f))
        }
    }
    if (showNavigator) {
        ModalBottomSheet(onDismissRequest = { showNavigator = false }) {
            NavigatorGrid(
                s = s,
                onSelect = {
                    vm.goTo(it)
                    showNavigator = false
                },
                onSubmit = {
                    showNavigator = false
                    showSubmit = true
                },
            )
        }
    }
    if (showSubmit) {
        val unanswered = s.questions.size - s.answeredCount
        AlertDialog(
            onDismissRequest = { showSubmit = false },
            title = { Text("Submit?") },
            text = {
                Text(
                    buildString {
                        append("You answered ${s.answeredCount} of ${s.questions.size}.")
                        if (unanswered > 0) append(" $unanswered unanswered will be marked wrong — there is no guessing penalty, so answer everything.")
                        if (s.flagged.isNotEmpty()) append(" ${s.flagged.size} flagged for review.")
                    },
                )
            },
            confirmButton = { TextButton(onClick = { showSubmit = false; finish() }) { Text("Submit") } },
            dismissButton = { TextButton(onClick = { showSubmit = false }) { Text("Keep working") } },
        )
    }
    if (showExit) {
        val practice = s.mode == QuizMode.PRACTICE
        val close: (() -> Unit) -> Unit = { act -> showExit = false; act() }
        AlertDialog(
            onDismissRequest = { showExit = false },
            title = { Text("Leave this session?") },
            text = {
                Text(
                    if (practice) "Save it to go on from here another time, or finish it now for a summary. Checked answers count either way."
                    else "Save it to go on another time. The clock stops until then. Finishing grades it now, and discarding throws it away.",
                )
            },
            // Four ways on, so they stand below each other.
            confirmButton = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(onClick = { close { vm.putQuizAside(); nav.leave(Routes.QUIZ) } }, modifier = Modifier.fillMaxWidth()) { Text("Save for later") }
                    FilledTonalButton(onClick = { close { finish() } }, modifier = Modifier.fillMaxWidth()) { Text("Finish now") }
                    Row {
                        TextButton(onClick = { close { vm.abandonQuiz(); nav.leave(Routes.QUIZ) } }, modifier = Modifier.weight(1f)) { Text("Discard", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { showExit = false }, modifier = Modifier.weight(1f)) { Text("Keep going") }
                    }
                }
            },
        )
    }
}

@Composable
private fun QuestionHeader(s: QuizSession, i: Int, q: Question, bookmarked: Boolean, onBookmark: () -> Unit, onFlag: () -> Unit) {
    val content = LocalContent.current
    val topic = content.topic(q.topicId)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(topic?.title.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                Pill(q.subtopic)
                Pill(listOf("", "Easy", "Medium", "Hard").getOrElse(q.difficulty) { "Medium" })
            }
        }
        if (s.mode == QuizMode.TEST) {
            val flagged = i in s.flagged
            IconButton(onClick = onFlag) {
                Icon(
                    if (flagged) Icons.Filled.Flag else Icons.Outlined.OutlinedFlag,
                    contentDescription = if (flagged) "Unflag" else "Flag for review",
                    tint = if (flagged) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onBookmark) {
            Icon(if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark question")
        }
    }
}

@Composable
private fun QuizControls(
    s: QuizSession,
    revealed: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCheck: () -> Unit,
    onSubmit: () -> Unit,
    onFinish: () -> Unit,
) {
    val last = s.index == s.questions.lastIndex
    val answered = QuizEngine.isComplete(s.current, s.answers[s.index])
    BottomAppBar {
        FilledTonalIconButton(onClick = onPrev, enabled = s.index > 0) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous question")
        }
        Spacer(Modifier.weight(1f))
        when {
            s.mode == QuizMode.PRACTICE && !revealed -> {
                TextButton(onClick = onNext, enabled = !last) { Text("Skip") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onCheck, enabled = answered) { Text("Check") }
            }
            s.mode == QuizMode.PRACTICE && last -> Button(onClick = onFinish) { Text("Finish") }
            s.mode == QuizMode.PRACTICE -> Button(onClick = onNext) {
                Text("Next")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
            last -> Button(onClick = onSubmit) { Text("Submit test") }
            else -> Button(onClick = onNext) {
                Text("Next")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}

private val sideTabs = listOf("Scratchpad", "Reference", "My notes")

@Composable
private fun SidePanel(vm: AppViewModel, q: Question, user: UserData, sketch: Sketch?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            sideTabs.forEachIndexed { i, label -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }) }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> if (sketch != null) Scratchpad(sketch, Modifier.fillMaxSize())
                1 -> ReferencePane(q.topicId, Modifier.fillMaxSize())
                else -> NotesPane(vm, q, user)
            }
        }
    }
}

@Composable
private fun NotesPane(vm: AppViewModel, q: Question, user: UserData) {
    var text by remember(q.id) { mutableStateOf(user.questionNotes[q.id].orEmpty()) }
    LaunchedEffect(q.id, text) {
        delay(600)
        if (text != user.questionNotes[q.id].orEmpty()) vm.setNote(q.id, text)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Private notes on this question — they show up again whenever you see it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxSize(), placeholder = { Text("e.g. remember to use line-to-line voltage") })
    }
}

/** A searchable formula reference — practice finding formulas the way you will in the handbook. */
@Composable
fun ReferencePane(topicId: String, modifier: Modifier = Modifier) {
    val content = LocalContent.current
    var query by rememberSaveable { mutableStateOf("") }
    val rows = remember(query, topicId) {
        val all = content.topics.flatMap { t -> t.formulas.map { t to it } }
        if (query.isBlank()) all.filter { it.first.id == topicId }
        else {
            val needle = query.trim().lowercase()
            all.filter { (t, f) -> needle in "${t.title} ${f.n} ${plainText(f.f)} ${f.v}".lowercase() }
        }
    }
    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text("Search all formulas (like Ctrl+F)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows) { (t, f) -> FormulaCard(f, if (t.id == topicId && query.isBlank()) null else t.short) }
            if (rows.isEmpty()) item { Text("No matches.", modifier = Modifier.padding(8.dp)) }
        }
    }
}

@Composable
private fun NavigatorGrid(s: QuizSession, onSelect: (Int) -> Unit, onSubmit: () -> Unit) {
    val ext = FeColors.extended
    Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
        Text("Questions", style = MaterialTheme.typography.titleLarge)
        Text(
            "${s.answeredCount}/${s.questions.size} answered" + if (s.flagged.isNotEmpty()) " · ${s.flagged.size} flagged" else "",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        ) {
            s.questions.indices.forEach { i ->
                val answered = s.answers[i]?.isEmpty == false
                val revealed = s.isRevealed(i)
                val correct = revealed && QuizEngine.isCorrect(s.questions[i], s.answers[i])
                val container = when {
                    revealed && correct -> ext.successContainer
                    revealed -> MaterialTheme.colorScheme.errorContainer
                    // Neither green nor red, whatever the accent.
                    answered -> MaterialTheme.colorScheme.inverseSurface
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                Surface(
                    onClick = { onSelect(i) },
                    shape = CircleShape,
                    color = container,
                    border = when {
                        i == s.index -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        i in s.flagged -> BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
                        else -> null
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = if (i in s.flagged && container != MaterialTheme.colorScheme.inverseSurface) MaterialTheme.colorScheme.tertiary else Color.Unspecified)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Outline = flagged", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (s.mode == QuizMode.TEST) Button(onClick = onSubmit) { Text("Submit test") }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = Color.Transparent)
    }
}
