package com.feundation.app.data

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class TopicProgress(
    val topic: Topic,
    val attempted: Int,
    val seen: Int,
    val correct: Int,
    /** Share of the topic's questions whose most recent attempt was correct. */
    val mastery: Double,
    /** All-time correct / attempts, or null if never attempted. */
    val accuracy: Double?,
    val cardsDue: Int,
    val cardsNew: Int,
) {
    val coverage: Double get() = if (topic.questions.isEmpty()) 0.0 else attempted.toDouble() / topic.questions.size
    /** Exam weight × weakness: where the next hour of study pays off most. */
    val priority: Double get() = topic.weight * (1.0 - mastery)
}

data class SubtopicProgress(val name: String, val total: Int, val attempted: Int, val lastCorrect: Int)

/** A subtopic that costs points on the exam. */
data class WeakSpot(val topic: Topic, val subtopic: String, val attempted: Int, val right: Int, val questions: List<Question>)

/** A subtopic whose answers are right but take longer than the exam allows. */
data class SlowSpot(val topic: Topic, val subtopic: String, val averageMs: Long, val questions: List<Question>)

object Analytics {
    /** A question open for longer than this was most likely left lying. */
    private const val LONGEST_MS = 10 * 60_000L

    /** Answers that a subtopic needs before it is judged. */
    private const val ENOUGH = 3

    /** Right answers above this share are good enough. */
    private const val GOOD = 0.8

    /**
     * The subtopics with the most to win, by their part of the exam and the share of wrong answers. Those with few answers
     * are left out, as one slip says little.
     */
    fun weakSpots(content: ContentLibrary, user: UserData, most: Int = 5): List<WeakSpot> =
        content.topics.flatMap { topic ->
            topic.questions.groupBy { it.subtopic }.mapNotNull { (name, questions) ->
                val stats = questions.mapNotNull { user.questionStats[it.id] }
                val right = stats.count { it.lastCorrect }
                if (stats.size < ENOUGH || right > GOOD * stats.size) return@mapNotNull null
                val lost = topic.weight * questions.size / topic.questions.size * (stats.size - right) / stats.size
                lost to WeakSpot(topic, name, stats.size, right, questions)
            }
        }.sortedByDescending { it.first }.take(most).map { it.second }

    /** The subtopics that are answered well but too slowly, by the exam time they cost. */
    fun slowSpots(content: ContentLibrary, user: UserData, most: Int = 5): List<SlowSpot> =
        content.topics.flatMap { topic ->
            topic.questions.groupBy { it.subtopic }.mapNotNull { (name, questions) ->
                val stats = questions.mapNotNull { user.questionStats[it.id] }
                if (stats.size < ENOUGH || stats.count { it.lastCorrect } <= GOOD * stats.size) return@mapNotNull null
                val average = stats.map { (it.timeMs / it.seen.coerceAtLeast(1)).coerceAtMost(LONGEST_MS) }.average().toLong()
                if (average <= QuizEngine.PACE_MS) return@mapNotNull null
                topic.weight * questions.size / topic.questions.size * (average - QuizEngine.PACE_MS) to SlowSpot(topic, name, average, questions)
            }
        }.sortedByDescending { it.first }.take(most).map { it.second }

    fun topicProgress(topic: Topic, user: UserData, today: Long): TopicProgress {
        var attempted = 0
        var seen = 0
        var correct = 0
        var mastered = 0
        topic.questions.forEach { q ->
            val s = user.questionStats[q.id] ?: return@forEach
            attempted++
            seen += s.seen
            correct += s.correct
            if (s.lastCorrect) mastered++
        }
        return TopicProgress(
            topic = topic,
            attempted = attempted,
            seen = seen,
            correct = correct,
            mastery = if (topic.questions.isEmpty()) 0.0 else mastered.toDouble() / topic.questions.size,
            accuracy = if (seen == 0) null else correct.toDouble() / seen,
            cardsDue = Srs.dueCount(topic.cards, user, today),
            cardsNew = Srs.newCount(topic.cards, user),
        )
    }

    fun allProgress(content: ContentLibrary, user: UserData, today: Long) =
        content.topics.map { topicProgress(it, user, today) }

    fun subtopics(topic: Topic, user: UserData): List<SubtopicProgress> =
        topic.subtopics.map { name ->
            val qs = topic.questions.filter { it.subtopic == name }
            SubtopicProgress(
                name = name,
                total = qs.size,
                attempted = qs.count { user.questionStats.containsKey(it.id) },
                lastCorrect = qs.count { user.questionStats[it.id]?.lastCorrect == true },
            )
        }

    /** Exam-weighted mastery across all knowledge areas, 0..1. An estimate, not a score prediction. */
    fun readiness(progress: List<TopicProgress>): Double {
        val totalWeight = progress.sumOf { it.topic.weight }
        if (totalWeight == 0.0) return 0.0
        return progress.sumOf { it.topic.weight * it.mastery } / totalWeight
    }

    fun streak(user: UserData, today: Long): Int {
        var d = if (user.day(today).active) today else today - 1
        var count = 0
        while (user.day(d).active) {
            count++
            d--
        }
        return count
    }

    fun totals(user: UserData): Pair<Int, Int> {
        val seen = user.questionStats.values.sumOf { it.seen }
        val correct = user.questionStats.values.sumOf { it.correct }
        return seen to correct
    }

    fun missedIds(user: UserData, content: ContentLibrary): List<String> =
        user.questionStats.filter { (id, s) -> !s.lastCorrect && content.questionsById.containsKey(id) }
            .entries.sortedByDescending { it.value.lastSeen }.map { it.key }

    // ---- Study plan ----

    data class PlanTopic(val topic: Topic, val hours: Double)
    data class PlanWeek(val index: Int, val startDay: Long, val topics: List<PlanTopic>, val tasks: List<String>, val isReview: Boolean)

    fun studyPlan(content: ContentLibrary, user: UserData, today: Long): List<PlanWeek> {
        val examDay = user.examDate ?: (today + 12 * 7)
        val weeks = max(1, ceil((examDay - today) / 7.0).toInt())
        val reviewWeeks = when {
            weeks >= 8 -> 2
            weeks >= 3 -> 1
            else -> 0
        }
        val studyWeeks = max(1, weeks - reviewWeeks)
        val progress = allProgress(content, user, today)
        // Allocate hours by exam weight, boosted for weak topics.
        val shares = progress.associate { it.topic.id to it.topic.weight * (1.25 - it.mastery) }
        val totalShare = shares.values.sum().takeIf { it > 0 } ?: 1.0
        val studyHours = user.hoursPerWeek * studyWeeks.toDouble()
        val ordered = progress.sortedByDescending { it.priority }
        val perWeekTarget = studyHours / studyWeeks
        val buckets = MutableList(studyWeeks) { mutableListOf<PlanTopic>() }
        val load = DoubleArray(studyWeeks)
        var w = 0
        ordered.forEach { p ->
            val hours = ((shares.getValue(p.topic.id) / totalShare) * studyHours * 2).roundToInt() / 2.0
            if (load[w] >= perWeekTarget && w < studyWeeks - 1) w++
            buckets[w] += PlanTopic(p.topic, max(0.5, hours))
            load[w] += hours
        }
        val result = mutableListOf<PlanWeek>()
        for (i in 0 until studyWeeks) {
            result += PlanWeek(
                index = i,
                startDay = today + i * 7L,
                topics = buckets[i],
                tasks = listOf(
                    "Read notes and formulas for this week's topics",
                    "Practice questions in each topic until mastery > 70%",
                    "10–15 min of due flashcards daily",
                    "End of week: 20-question mixed timed test",
                ),
                isReview = false,
            )
        }
        for (r in 0 until reviewWeeks) {
            val i = studyWeeks + r
            result += PlanWeek(
                index = i,
                startDay = today + i * 7L,
                topics = emptyList(),
                tasks = if (r == reviewWeeks - 1) listOf(
                    "Half-length mock exam early in the week",
                    "Clear the Mistakes set",
                    "Skim every formula sheet; know where each lives in the handbook",
                    "Light review only in the last two days — rest before exam day",
                ) else listOf(
                    "Full-length timed mock exam",
                    "Re-work every missed mock question",
                    "Target the three lowest-mastery topics",
                    "Daily flashcards",
                ),
                isReview = true,
            )
        }
        return result
    }
}
