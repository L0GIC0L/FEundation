package com.feundation.app.data

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class QuizMode { PRACTICE, TEST }

enum class QuestionSource(val label: String) { ALL("All"), UNSEEN("Unseen"), MISSED("Missed"), BOOKMARKED("Saved") }

@Serializable
data class Answer(
    val selected: Set<Int> = emptySet(),
    val text: String = "",
    /** The choices of an ORDER question, in the order they were put in. */
    val order: List<Int> = emptyList(),
    /** Choice to partner of a MATCH question. */
    val pairs: Map<Int, Int> = emptyMap(),
) {
    val isEmpty: Boolean get() = selected.isEmpty() && text.isBlank() && order.isEmpty() && pairs.isEmpty()

    /** With [choice] put at the end of the order, or taken out of it. */
    fun ordered(choice: Int) = copy(order = if (choice in order) order - choice else order + choice)

    /** With [choice] matched with [partner], which is taken from any other choice, or with none. */
    fun paired(choice: Int, partner: Int?) =
        copy(pairs = pairs.filter { it.key != choice && it.value != partner } + if (partner == null) emptyMap() else mapOf(choice to partner))
}

data class QuizSession(
    val title: String,
    val kind: String,
    val mode: QuizMode,
    val questions: List<Question>,
    /** Display order of choices per question: displayed position → original choice index. */
    val choiceOrder: List<List<Int>>,
    val index: Int = 0,
    val answers: Map<Int, Answer> = emptyMap(),
    val checked: Set<Int> = emptySet(),
    val flagged: Set<Int> = emptySet(),
    val startedAt: Long = System.currentTimeMillis(),
    val timeLimitMs: Long? = null,
    val timeSpent: Map<Int, Long> = emptyMap(),
    val shownAt: Long = System.currentTimeMillis(),
    /** Time on the clock from before the session was last put aside; [startedAt] is when it was taken up again. */
    val elapsedBefore: Long = 0,
    /** Stays the same when the session is put aside and taken up again. */
    val id: Long = startedAt,
    /** The time meant for each question, when pace is trained. Nothing ends when it is over. */
    val paceMs: Long? = null,
) {
    val current: Question get() = questions[index]
    val answeredCount: Int get() = answers.count { !it.value.isEmpty }
    fun isRevealed(i: Int) = mode == QuizMode.PRACTICE && i in checked
    fun elapsed(now: Long): Long = elapsedBefore + now - startedAt

    /** The time spent on the question on show, which stops once it is checked. */
    fun onCurrent(now: Long): Long = (timeSpent[index] ?: 0) + if (index in checked) 0 else (now - shownAt).coerceAtLeast(0)

    /** How many questions took longer than [ms]. */
    fun slowerThan(ms: Long): Int = questions.indices.count { (timeSpent[it] ?: 0) > ms }

    /** With the time spent on the question on show up to [now]; that of a checked one has ended. */
    fun withTimeUntil(now: Long): QuizSession =
        if (index in checked) this else copy(timeSpent = timeSpent + (index to ((timeSpent[index] ?: 0) + now - shownAt)), shownAt = now)

    /** The questions at [keep] alone, with all that belongs to them. */
    fun only(keep: List<Int>): QuizSession {
        val to = keep.withIndex().associate { (new, old) -> old to new }
        return copy(
            questions = keep.map { questions[it] },
            choiceOrder = keep.map { choiceOrder[it] },
            index = to[index] ?: 0,
            answers = answers.filterKeys { it in to }.mapKeys { to.getValue(it.key) },
            checked = checked.mapNotNull { to[it] }.toSet(),
            flagged = flagged.mapNotNull { to[it] }.toSet(),
            timeSpent = timeSpent.filterKeys { it in to }.mapKeys { to.getValue(it.key) },
        )
    }
}

/** A session that was not finished, as it is kept on the phone. Questions are kept by id. */
@Serializable
data class SavedQuiz(
    val id: Long,
    val title: String,
    val kind: String,
    val mode: QuizMode,
    val questions: List<String>,
    val choiceOrder: List<List<Int>>,
    val index: Int = 0,
    val answers: Map<Int, Answer> = emptyMap(),
    val checked: Set<Int> = emptySet(),
    val flagged: Set<Int> = emptySet(),
    val timeSpent: Map<Int, Long> = emptyMap(),
    val timeLimitMs: Long? = null,
    val elapsedMs: Long = 0,
    val paceMs: Long? = null,
    /** The scratchpad of each question that has something on it: its lines, as [Stroke.text]. */
    val sketches: Map<String, List<String>> = emptyMap(),
) {
    val answered: Int get() = answers.count { !it.value.isEmpty }
    val remainingMs: Long? get() = timeLimitMs?.let { (it - elapsedMs).coerceAtLeast(0) }

    /** The session with its clock running again from [now], or null when none of its questions is left in the app. */
    fun resume(content: ContentLibrary, now: Long = System.currentTimeMillis()): QuizSession? {
        val found = questions.map { content.questionsById[it] }
        val keep = found.indices.filter { i -> found[i] != null && choiceOrder.getOrNull(i)?.sorted() == found[i]!!.shuffled.indices.toList() }
        if (keep.isEmpty()) return null
        val gone = content.allQuestions.first() // Stands in for a question that is no longer there until only() leaves it out.
        return QuizSession(
            title = title, kind = kind, mode = mode, questions = found.map { it ?: gone }, choiceOrder = questions.indices.map { choiceOrder.getOrElse(it) { emptyList() } },
            index = index, answers = answers, checked = checked, flagged = flagged, startedAt = now, timeLimitMs = timeLimitMs,
            timeSpent = timeSpent, shownAt = now, elapsedBefore = elapsedMs, id = id, paceMs = paceMs,
        ).only(keep)
    }
}

fun QuizSession.saved(now: Long = System.currentTimeMillis()): SavedQuiz = withTimeUntil(now).let { s ->
    SavedQuiz(
        id = s.id, title = s.title, kind = s.kind, mode = s.mode, questions = s.questions.map { it.id }, choiceOrder = s.choiceOrder, index = s.index,
        answers = s.answers, checked = s.checked, flagged = s.flagged, timeSpent = s.timeSpent, timeLimitMs = s.timeLimitMs, elapsedMs = s.elapsed(now), paceMs = s.paceMs,
    )
}

/** With [quiz] among the unfinished ones, the latest first. */
fun UserData.keep(quiz: SavedQuiz): UserData = copy(unfinished = listOf(quiz) + unfinished.filter { it.id != quiz.id })

fun UserData.drop(quizId: Long): UserData = copy(unfinished = unfinished.filter { it.id != quizId })

data class QuizResult(
    val session: QuizSession,
    val correct: List<Boolean>,
    val durationMs: Long,
) {
    val score: Int get() = correct.count { it }
    val total: Int get() = correct.size
    val percent: Int get() = if (total == 0) 0 else (100.0 * score / total).roundToInt()
}

object QuizEngine {
    /** What the exam leaves for one question: 110 in 5 hours 20 minutes, or nearly 3 minutes. */
    const val PACE_MS = 3 * 60_000L

    fun parseNumber(text: String): Double? =
        text.trim().replace(",", "").replace("−", "-").replace("–", "-").replace(" ", "").toDoubleOrNull()

    /** Whether [a] can be checked: something is answered, and with an order or pairs, all of it. */
    fun isComplete(q: Question, a: Answer?): Boolean = when {
        a == null || a.isEmpty -> false
        q.type == QType.ORDER -> a.order.size == q.choices.size
        q.type == QType.MATCH -> a.pairs.size == q.choices.size
        else -> true
    }

    fun isCorrect(q: Question, a: Answer?): Boolean {
        if (a == null) return false
        return when (q.type) {
            QType.SINGLE, QType.MULTI -> a.selected == q.correct
            QType.ORDER -> a.order == q.choices.indices.toList()
            QType.MATCH -> a.pairs == q.choices.indices.associateWith { it }
            QType.NUMERIC -> {
                val v = parseNumber(a.text) ?: return false
                val target = q.numeric ?: return false
                abs(v - target) <= max(q.tolerance * abs(target), 1e-9)
            }
        }
    }

    fun newSession(
        title: String,
        kind: String,
        mode: QuizMode,
        questions: List<Question>,
        timeLimitMs: Long? = null,
        random: Random = Random.Default,
        paceMs: Long? = null,
    ) = QuizSession(
        title = title,
        kind = kind,
        mode = mode,
        questions = questions,
        choiceOrder = questions.map { q -> q.shuffled.indices.shuffled(random) },
        timeLimitMs = timeLimitMs,
        paceMs = paceMs,
    )

    /**
     * Weighted sample without replacement: missed questions are 3× as likely as already-correct
     * ones, unseen 2×, so practice naturally drifts toward what you don't know yet.
     */
    fun pick(
        pool: List<Question>,
        count: Int,
        user: UserData,
        source: QuestionSource,
        random: Random = Random.Default,
    ): List<Question> {
        val filtered = when (source) {
            QuestionSource.ALL -> pool
            QuestionSource.UNSEEN -> pool.filter { user.questionStats[it.id] == null }
            QuestionSource.MISSED -> pool.filter { user.questionStats[it.id]?.let { s -> !s.lastCorrect } == true }
            QuestionSource.BOOKMARKED -> pool.filter { it.id in user.bookmarks }
        }
        return filtered
            .map { q ->
                val s = user.questionStats[q.id]
                val w = when {
                    s == null -> 2.0
                    !s.lastCorrect -> 3.0
                    else -> 1.0
                }
                q to random.nextDouble().pow(1.0 / w)
            }
            .sortedByDescending { it.second }
            .take(count)
            .map { it.first }
    }

    /** Spec-weighted mock exam: each area gets questions in proportion to its NCEES range midpoint. */
    fun mockExam(content: ContentLibrary, user: UserData, total: Int, random: Random = Random.Default): List<Question> {
        val raw = content.topics.map { it to total * it.weight / content.totalWeight }
        val counts = raw.associate { (t, x) -> t.id to x.toInt() }.toMutableMap()
        var remaining = total - counts.values.sum()
        raw.sortedByDescending { (_, x) -> x - x.toInt() }.forEach { (t, _) ->
            if (remaining > 0) {
                counts[t.id] = counts.getValue(t.id) + 1
                remaining--
            }
        }
        return content.topics.flatMap { t ->
            val n = minOf(counts.getValue(t.id), t.questions.size)
            pick(t.questions, n, user, QuestionSource.ALL, random)
        }
    }

    fun dailyQuestion(content: ContentLibrary, day: Long): Question {
        val all = content.allQuestions.sortedBy { it.id }
        return all[Random(day).nextInt(all.size)]
    }

    fun grade(session: QuizSession, endedAt: Long = System.currentTimeMillis()): QuizResult =
        QuizResult(
            session = session,
            correct = session.questions.mapIndexed { i, q -> isCorrect(q, session.answers[i]) },
            durationMs = session.elapsed(endedAt),
        )

    /** Fold one graded attempt into the user's history. */
    fun record(user: UserData, q: Question, correct: Boolean, timeMs: Long, now: Long = System.currentTimeMillis()): UserData {
        val prev = user.questionStats[q.id] ?: QStat()
        val stat = prev.copy(
            seen = prev.seen + 1,
            correct = prev.correct + if (correct) 1 else 0,
            lastCorrect = correct,
            lastSeen = now,
            timeMs = prev.timeMs + timeMs,
        )
        return user.copy(questionStats = user.questionStats + (q.id to stat))
            .updateDay { it.copy(answered = it.answered + 1, correct = it.correct + if (correct) 1 else 0) }
    }
}
