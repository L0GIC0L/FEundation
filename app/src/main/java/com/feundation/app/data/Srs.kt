package com.feundation.app.data

import kotlin.math.max
import kotlin.math.roundToInt

enum class Rating { AGAIN, HARD, GOOD, EASY }

/** A small SM-2 style spaced-repetition scheduler (the same family Anki uses). */
object Srs {
    private const val MIN_EASE = 1.3

    fun schedule(state: CardState?, rating: Rating, today: Long): CardState {
        val s = state ?: CardState()
        return when (rating) {
            Rating.AGAIN -> s.copy(
                reps = 0, interval = 0, due = today, lapses = s.lapses + 1,
                ease = max(MIN_EASE, s.ease - 0.2), lastReviewed = today,
            )
            Rating.HARD -> {
                val iv = if (s.reps == 0) 1 else max(1, (s.interval * 1.2).roundToInt())
                s.copy(reps = s.reps + 1, interval = iv, due = today + iv, ease = max(MIN_EASE, s.ease - 0.15), lastReviewed = today)
            }
            Rating.GOOD -> {
                val iv = when (s.reps) {
                    0 -> 1
                    1 -> 3
                    else -> max(s.interval + 1, (s.interval * s.ease).roundToInt())
                }
                s.copy(reps = s.reps + 1, interval = iv, due = today + iv, lastReviewed = today)
            }
            Rating.EASY -> {
                val iv = when (s.reps) {
                    0 -> 4
                    1 -> 6
                    else -> max(s.interval + 2, (s.interval * s.ease * 1.3).roundToInt())
                }
                s.copy(reps = s.reps + 1, interval = iv, due = today + iv, ease = s.ease + 0.15, lastReviewed = today)
            }
        }
    }

    fun label(state: CardState?, rating: Rating, today: Long): String {
        if (rating == Rating.AGAIN) return "<1m"
        val days = (schedule(state, rating, today).due - today).toInt()
        return when {
            days < 30 -> "${days}d"
            days < 365 -> "${(days / 30.0).let { if (it < 10) "%.1f".format(it) else it.roundToInt().toString() }}mo"
            else -> "%.1fy".format(days / 365.0)
        }
    }

    fun isDue(state: CardState?, today: Long) = state != null && state.due <= today

    /** Cards for today's review: everything due, plus new cards up to the daily allowance. */
    fun buildQueue(cards: List<Flashcard>, user: UserData, today: Long): List<Flashcard> {
        val due = cards.filter { isDue(user.cardStates[it.id], today) }
            .sortedBy { user.cardStates[it.id]?.due ?: today }
        val newAllowed = max(0, user.newCardsPerDay - user.day(today).newCards)
        val fresh = cards.filter { user.cardStates[it.id] == null }.take(newAllowed)
        return due + fresh
    }

    fun dueCount(cards: List<Flashcard>, user: UserData, today: Long) =
        cards.count { isDue(user.cardStates[it.id], today) }

    fun newCount(cards: List<Flashcard>, user: UserData) =
        cards.count { user.cardStates[it.id] == null }
}
