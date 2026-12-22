package com.feundation.app.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class QuizMode { PRACTICE, TEST }

enum class QuestionSource(val label: String) { ALL("All"), UNSEEN("Unseen"), MISSED("Missed"), BOOKMARKED("Saved") }

data class Answer(val selected: Set<Int> = emptySet(), val text: String = "") {
    val isEmpty: Boolean get() = selected.isEmpty() && text.isBlank()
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
) {
    val current: Question get() = questions[index]
    val answeredCount: Int get() = answers.count { !it.value.isEmpty }
    fun isRevealed(i: Int) = mode == QuizMode.PRACTICE && i in checked
}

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
    fun parseNumber(text: String): Double? =
        text.trim().replace(",", "").replace("−", "-").replace("–", "-").replace(" ", "").toDoubleOrNull()

    fun isCorrect(q: Question, a: Answer?): Boolean {
        if (a == null) return false
        return when (q.type) {
            QType.SINGLE, QType.MULTI -> a.selected == q.correct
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
    ) = QuizSession(
        title = title,
        kind = kind,
        mode = mode,
        questions = questions,
        choiceOrder = questions.map { q -> q.choices.indices.shuffled(random) },
        timeLimitMs = timeLimitMs,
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
            durationMs = endedAt - session.startedAt,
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
