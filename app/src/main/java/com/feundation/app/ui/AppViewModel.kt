package com.feundation.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.feundation.app.FeApp
import com.feundation.app.data.Answer
import com.feundation.app.data.Backup
import com.feundation.app.data.CardState
import com.feundation.app.data.ContentLibrary
import com.feundation.app.data.Flashcard
import com.feundation.app.data.QType
import com.feundation.app.data.Question
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.QuizResult
import com.feundation.app.data.QuizSession
import com.feundation.app.data.Rating
import com.feundation.app.data.SessionRecord
import com.feundation.app.data.Srs
import com.feundation.app.data.TopicScore
import com.feundation.app.data.UiPrefs
import com.feundation.app.data.UserData
import com.feundation.app.data.today
import com.feundation.app.data.updateDay
import com.feundation.app.reminders.ReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CardSession(
    val title: String,
    val queue: List<Flashcard>,
    val position: Int = 0,
    val flipped: Boolean = false,
    val reviewed: Int = 0,
    val again: Int = 0,
) {
    val current: Flashcard? get() = queue.getOrNull(position)
    val done: Boolean get() = position >= queue.size
}

enum class FocusPhase { FOCUS, BREAK }

data class FocusState(
    val phase: FocusPhase = FocusPhase.FOCUS,
    val running: Boolean = false,
    val endAt: Long = 0,
    val remainingMs: Long = 25 * 60_000L,
    val totalMs: Long = 25 * 60_000L,
    val completedToday: Int = 0,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as FeApp).repository

    private val _content = MutableStateFlow<ContentLibrary?>(null)
    val content: StateFlow<ContentLibrary?> = _content.asStateFlow()

    private val loadedUser: StateFlow<UserData?> = repo.data.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val user: StateFlow<UserData> = loadedUser.map { it ?: UserData() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserData())

    val ready: StateFlow<Boolean> = combine(_content, loadedUser) { c, u -> c != null && u != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _look = MutableStateFlow<UiPrefs?>(null)

    /** The look and motion chosen in Settings; null until they are read. */
    val look: StateFlow<UiPrefs?> = _look.asStateFlow()

    private val _quiz = MutableStateFlow<QuizSession?>(null)
    val quiz: StateFlow<QuizSession?> = _quiz.asStateFlow()

    private val _result = MutableStateFlow<QuizResult?>(null)
    val result: StateFlow<QuizResult?> = _result.asStateFlow()

    private val _cards = MutableStateFlow<CardSession?>(null)
    val cards: StateFlow<CardSession?> = _cards.asStateFlow()

    private val _focus = MutableStateFlow(FocusState())
    val focus: StateFlow<FocusState> = _focus.asStateFlow()

    /** Scratchpad strokes per question id, kept for the life of the quiz session. */
    val scratch = mutableStateMapOf<String, SnapshotStateList<List<Offset>>>()

    init {
        viewModelScope.launch {
            _content.value = withContext(Dispatchers.Default) { ContentLibrary.load(getApplication()) }
        }
        viewModelScope.launch {
            _look.value = loadedUser.filterNotNull().first().look
            // The screen follows a finger on the color slider at once. Of what comes while one look is being saved, only the last is saved next.
            _look.drop(1).filterNotNull().collect { look -> repo.update { it.copy(look = look) } }
        }
        viewModelScope.launch {
            loadedUser.collect { u ->
                if (u != null && !_focus.value.running) {
                    val ms = u.focusMinutes * 60_000L
                    _focus.update { if (it.phase == FocusPhase.FOCUS && it.remainingMs == it.totalMs) it.copy(remainingMs = ms, totalMs = ms) else it }
                }
            }
        }
    }

    fun update(transform: (UserData) -> UserData) {
        viewModelScope.launch { repo.update(transform) }
    }

    // ---------- Settings ----------
    fun changeLook(change: UiPrefs.() -> UiPrefs) = _look.update { it?.change() }
    fun setExamDate(day: Long?) = update { it.copy(examDate = day) }
    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        update { it.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute) }
        val ctx = getApplication<Application>()
        if (enabled) ReminderWorker.schedule(ctx, hour, minute) else ReminderWorker.cancel(ctx)
    }
    fun toggleBookmark(id: String) = update { u ->
        u.copy(bookmarks = if (id in u.bookmarks) u.bookmarks - id else u.bookmarks + id)
    }
    fun setNote(id: String, text: String) = update { u ->
        u.copy(questionNotes = if (text.isBlank()) u.questionNotes - id else u.questionNotes + (id to text))
    }
    fun resetProgress() = update { u ->
        UserData(
            examDate = u.examDate, dailyGoal = u.dailyGoal, newCardsPerDay = u.newCardsPerDay,
            look = u.look, hoursPerWeek = u.hoursPerWeek,
            reminderEnabled = u.reminderEnabled, reminderHour = u.reminderHour, reminderMinute = u.reminderMinute,
            focusMinutes = u.focusMinutes, breakMinutes = u.breakMinutes,
        )
    }

    // ---------- Backup ----------
    /** Writes all progress and settings to a user-chosen file. Returns a message for the UI. */
    suspend fun exportBackup(uri: Uri): String = viewModelScope.async(Dispatchers.IO) {
        try {
            val text = Backup.encode(repo.data.first())
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(text.encodeToByteArray())
            } ?: return@async "Couldn't open that location"
            "Backup saved"
        } catch (e: Exception) {
            "Backup failed: ${e.message ?: e.javaClass.simpleName}"
        }
    }.await()

    /** Replaces all progress and settings with a backup file's contents. Returns a message for the UI. */
    suspend fun importBackup(uri: Uri): String = viewModelScope.async(Dispatchers.IO) {
        try {
            val text = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.readBytes().decodeToString()
            } ?: return@async "Couldn't open that file"
            val restored = Backup.decode(text) ?: return@async "That file isn't an FEundation backup"
            repo.update { restored }
            _look.value = restored.look
            val ctx = getApplication<Application>()
            if (restored.reminderEnabled) ReminderWorker.schedule(ctx, restored.reminderHour, restored.reminderMinute)
            else ReminderWorker.cancel(ctx)
            "Progress restored"
        } catch (e: Exception) {
            "Restore failed: ${e.message ?: e.javaClass.simpleName}"
        }
    }.await()

    // ---------- Quiz ----------
    fun startQuiz(title: String, kind: String, mode: QuizMode, questions: List<Question>, timeLimitMs: Long? = null) {
        if (questions.isEmpty()) return
        scratch.clear()
        questions.forEach { scratch[it.id] = mutableStateListOf() }
        _result.value = null
        _quiz.value = QuizEngine.newSession(title, kind, mode, questions, timeLimitMs)
    }

    private fun editQuiz(f: (QuizSession) -> QuizSession) = _quiz.update { it?.let(f) }

    fun choose(originalIndex: Int) = editQuiz { s ->
        if (s.isRevealed(s.index)) return@editQuiz s
        val q = s.current
        val prev = s.answers[s.index] ?: Answer()
        val sel = when (q.type) {
            QType.MULTI -> if (originalIndex in prev.selected) prev.selected - originalIndex else prev.selected + originalIndex
            else -> setOf(originalIndex)
        }
        s.copy(answers = s.answers + (s.index to prev.copy(selected = sel)))
    }

    fun setNumeric(text: String) = editQuiz { s ->
        if (s.isRevealed(s.index)) return@editQuiz s
        val prev = s.answers[s.index] ?: Answer()
        s.copy(answers = s.answers + (s.index to prev.copy(text = text)))
    }

    /** Practice mode: reveal the answer and record the attempt immediately. */
    fun check() {
        val s = _quiz.value ?: return
        if (s.mode != QuizMode.PRACTICE || s.index in s.checked) return
        val q = s.current
        val ok = QuizEngine.isCorrect(q, s.answers[s.index])
        val spent = System.currentTimeMillis() - s.shownAt + (s.timeSpent[s.index] ?: 0)
        _quiz.value = s.copy(checked = s.checked + s.index, timeSpent = s.timeSpent + (s.index to spent))
        update { QuizEngine.record(it, q, ok, spent) }
    }

    fun goTo(i: Int) = editQuiz { s ->
        if (i !in s.questions.indices || i == s.index) return@editQuiz s
        val now = System.currentTimeMillis()
        val spent = if (s.index in s.checked) s.timeSpent else s.timeSpent + (s.index to ((s.timeSpent[s.index] ?: 0) + now - s.shownAt))
        s.copy(index = i, shownAt = now, timeSpent = spent)
    }

    fun next() = _quiz.value?.let { goTo(it.index + 1) }
    fun prev() = _quiz.value?.let { goTo(it.index - 1) }
    fun toggleFlag() = editQuiz { s ->
        s.copy(flagged = if (s.index in s.flagged) s.flagged - s.index else s.flagged + s.index)
    }

    /** Ends the session, records results, and returns true if there is a result to show. */
    fun finishQuiz(): Boolean {
        val s = _quiz.value ?: return false
        val now = System.currentTimeMillis()
        val graded = QuizEngine.grade(s, now)
        val keep = if (s.mode == QuizMode.PRACTICE) s.questions.indices.filter { it in s.checked } else s.questions.indices.toList()
        _quiz.value = null
        if (keep.isEmpty()) return false
        val result = QuizResult(
            session = s.copy(
                questions = keep.map { s.questions[it] },
                choiceOrder = keep.map { s.choiceOrder[it] },
                answers = keep.withIndex().mapNotNull { (newI, oldI) -> s.answers[oldI]?.let { newI to it } }.toMap(),
                flagged = keep.withIndex().filter { it.value in s.flagged }.map { it.index }.toSet(),
                checked = keep.indices.toSet(),
                index = 0,
            ),
            correct = keep.map { graded.correct[it] },
            durationMs = graded.durationMs,
        )
        _result.value = result
        update { u ->
            var nu = u
            if (s.mode == QuizMode.TEST) {
                keep.forEach { i ->
                    val spent = (s.timeSpent[i] ?: 0) + if (i == s.index) now - s.shownAt else 0
                    nu = QuizEngine.record(nu, s.questions[i], graded.correct[i], spent, now)
                }
            }
            val perTopic = result.session.questions.indices.groupBy { result.session.questions[it].topicId }
                .mapValues { (_, idx) -> TopicScore(idx.count { result.correct[it] }, idx.size) }
            val record = SessionRecord(
                at = now, kind = s.kind, title = s.title, total = result.total, correct = result.score,
                durationMs = result.durationMs, topics = perTopic,
            )
            nu = nu.copy(sessions = (nu.sessions + record).takeLast(300))
            if (s.kind == "daily") nu = nu.updateDay { it.copy(dailyDone = true) }
            nu
        }
        return true
    }

    fun abandonQuiz() {
        _quiz.value = null
        scratch.clear()
    }

    fun clearResult() {
        _result.value = null
    }

    // ---------- Flashcards ----------
    fun startCards(title: String, queue: List<Flashcard>) {
        _cards.value = if (queue.isEmpty()) null else CardSession(title, queue)
    }

    fun flipCard() = _cards.update { it?.copy(flipped = !it.flipped) }

    fun rateCard(rating: Rating) {
        val s = _cards.value ?: return
        val card = s.current ?: return
        val t = today()
        update { u ->
            val prev: CardState? = u.cardStates[card.id]
            val isNew = prev == null
            u.copy(cardStates = u.cardStates + (card.id to Srs.schedule(prev, rating, t)))
                .updateDay(t) { it.copy(cards = it.cards + 1, newCards = it.newCards + if (isNew) 1 else 0) }
        }
        // "Again" puts the card back at the end of this session's queue.
        val queue = if (rating == Rating.AGAIN) s.queue + card else s.queue
        _cards.value = s.copy(
            queue = queue, position = s.position + 1, flipped = false, reviewed = s.reviewed + 1,
            again = s.again + if (rating == Rating.AGAIN) 1 else 0,
        )
    }

    fun endCards() {
        _cards.value = null
    }

    // ---------- Focus timer ----------
    fun focusStart() = _focus.update { if (it.running) it else it.copy(running = true, endAt = System.currentTimeMillis() + it.remainingMs) }
    fun focusPause() = _focus.update { if (!it.running) it else it.copy(running = false, remainingMs = (it.endAt - System.currentTimeMillis()).coerceAtLeast(0)) }
    fun focusReset(phase: FocusPhase = _focus.value.phase) {
        val u = user.value
        val ms = (if (phase == FocusPhase.FOCUS) u.focusMinutes else u.breakMinutes) * 60_000L
        _focus.update { it.copy(phase = phase, running = false, remainingMs = ms, totalMs = ms) }
    }

    /** Called by the UI tick when the countdown reaches zero. */
    fun focusComplete() {
        val f = _focus.value
        if (!f.running) return
        if (f.phase == FocusPhase.FOCUS) {
            val minutes = (f.totalMs / 60_000L).toInt()
            update { u -> u.updateDay { it.copy(focusMin = it.focusMin + minutes) } }
            _focus.update { it.copy(completedToday = it.completedToday + 1) }
            focusReset(FocusPhase.BREAK)
        } else {
            focusReset(FocusPhase.FOCUS)
        }
    }
}
