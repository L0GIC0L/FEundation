package com.feundation.app.ui

import com.feundation.app.data.CardState
import com.feundation.app.data.ContentLibrary
import com.feundation.app.data.DayLog
import com.feundation.app.data.QStat
import com.feundation.app.data.SessionRecord
import com.feundation.app.data.UserData
import com.feundation.app.data.today

/** A made-up student, some weeks into the plan, for the screen tests. */
fun sampleStudent(content: ContentLibrary): UserData {
    val t = today()
    val hour = 3_600_000L
    val now = System.currentTimeMillis()
    val answered = content.allQuestions.filterIndexed { i, _ -> i % 5 != 0 && i % 7 != 3 }
    return UserData(
        examDate = t + 58,
        questionStats = answered.withIndex().associate { (i, q) ->
            val right = (i * 7) % 10 < 7
            q.id to QStat(seen = 2, correct = if (right) 2 else 1, lastCorrect = right, lastSeen = now - (i % 40) * 24 * hour, timeMs = 95_000)
        },
        cardStates = content.allCards.filterIndexed { i, _ -> i % 3 != 0 }.withIndex().associate { (i, c) -> c.id to CardState(interval = 3 + i % 9, reps = 2, due = t - 2 + i % 12, lastReviewed = t - 5) },
        bookmarks = content.allQuestions.take(4).map { it.id }.toSet(),
        sessions = listOf(48, 55, 52, 63, 60, 71, 68, 76, 74, 82).mapIndexed { i, score -> SessionRecord(at = now - (10 - i) * 48 * hour, kind = "quiz", title = "Quiz ${i + 1}", total = 50, correct = score / 2, durationMs = 4 * hour / 3) },
        days = (0L..100L).filter { it < 9 || it % 4 != 1L }.associate { ago -> t - ago to DayLog(answered = if (ago == 0L) 12 else ((ago * 13) % 45).toInt() + 3, correct = 8, cards = ((ago * 5) % 20).toInt(), focusMin = 25) },
        topicsRead = content.topics.take(5).map { it.id }.toSet(),
        confidence = content.topics.withIndex().associate { (i, topic) -> topic.id to 1 + (i * 3) % 5 },
    )
}
