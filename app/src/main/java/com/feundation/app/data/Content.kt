package com.feundation.app.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ---- Raw JSON shapes (assets/content/*.json) ----

@Serializable
data class NoteSection(val h: String, val p: List<String>)

@Serializable
data class Formula(val n: String, val f: String, val v: String = "")

@Serializable
private data class CardDef(val q: String, val a: String)

@Serializable
private data class QuestionDef(
    val s: String,
    val d: Int = 2,
    val t: String = "mc",
    val q: String,
    /** A [Circuit], if there is a drawing. */
    val fig: String? = null,
    val c: List<String> = emptyList(),
    val a: Int = -1,
    val m: List<Int> = emptyList(),
    val r: List<String> = emptyList(),
    val n: Double? = null,
    val tol: Double = 0.02,
    val u: String = "",
    val e: String,
)

@Serializable
private data class TopicDef(
    val id: String,
    val number: Int,
    val title: String,
    val short: String,
    val min: Int,
    val max: Int,
    val subtopics: List<String>,
    val summary: String,
    val notes: List<NoteSection>,
    val formulas: List<Formula>,
    val cards: List<CardDef>,
    val questions: List<QuestionDef>,
)

@Serializable
data class GuideItem(val h: String, val b: String)

@Serializable
data class GuideSection(val id: String, val title: String, val items: List<GuideItem>)

@Serializable
private data class GuideDef(val sections: List<GuideSection>)

// ---- App-facing model ----

/** ORDER: the choices are kept in their right order. MATCH: each choice belongs to the partner at the same place. */
enum class QType { SINGLE, MULTI, NUMERIC, ORDER, MATCH }

data class Question(
    val id: String,
    val topicId: String,
    val subtopic: String,
    val difficulty: Int,
    val type: QType,
    val stem: String,
    val choices: List<String>,
    val correct: Set<Int>,
    val numeric: Double?,
    val tolerance: Double,
    val unit: String,
    val explanation: String,
    /** What the choices of a MATCH question are matched with; those past the last choice belong to none. */
    val partners: List<String> = emptyList(),
    val circuit: Circuit? = null,
) {
    /** What is shuffled: the partners of a MATCH question, whose own choices stay as they are, and the choices of any other. */
    val shuffled: List<String> get() = if (type == QType.MATCH) partners else choices
}

data class Flashcard(val id: String, val topicId: String, val front: String, val back: String)

data class Topic(
    val id: String,
    val number: Int,
    val title: String,
    val short: String,
    val minQ: Int,
    val maxQ: Int,
    val subtopics: List<String>,
    val summary: String,
    val notes: List<NoteSection>,
    val formulas: List<Formula>,
    val cards: List<Flashcard>,
    val questions: List<Question>,
) {
    /** Midpoint of the NCEES question range; used as the topic's exam weight. */
    val weight: Double get() = (minQ + maxQ) / 2.0
}

class ContentLibrary(val topics: List<Topic>, val guide: List<GuideSection>) {
    val topicsById: Map<String, Topic> = topics.associateBy { it.id }
    val questionsById: Map<String, Question> = topics.flatMap { it.questions }.associateBy { it.id }
    val cardsById: Map<String, Flashcard> = topics.flatMap { it.cards }.associateBy { it.id }
    val allQuestions: List<Question> = topics.flatMap { it.questions }
    val allCards: List<Flashcard> = topics.flatMap { it.cards }
    val totalWeight: Double = topics.sumOf { it.weight }

    fun topic(id: String): Topic? = topicsById[id]

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Stable id derived from text, so progress survives content reordering. */
        fun stableId(prefix: String, text: String): String =
            prefix + Integer.toHexString(text.trim().hashCode())

        fun parse(topicJsons: List<String>, guideJson: String?): ContentLibrary {
            val topics = topicJsons.map { raw ->
                val t = json.decodeFromString(TopicDef.serializer(), raw)
                Topic(
                    id = t.id,
                    number = t.number,
                    title = t.title,
                    short = t.short,
                    minQ = t.min,
                    maxQ = t.max,
                    subtopics = t.subtopics,
                    summary = t.summary,
                    notes = t.notes,
                    formulas = t.formulas,
                    cards = t.cards.map { c ->
                        Flashcard(stableId("${t.id}-c-", c.q), t.id, c.q, c.a)
                    },
                    questions = t.questions.map { q ->
                        val type = when (q.t) {
                            "multi" -> QType.MULTI
                            "num" -> QType.NUMERIC
                            "order" -> QType.ORDER
                            "match" -> QType.MATCH
                            else -> QType.SINGLE
                        }
                        Question(
                            id = stableId("${t.id}-q-", q.q),
                            topicId = t.id,
                            subtopic = q.s,
                            difficulty = q.d,
                            type = type,
                            stem = q.q,
                            choices = q.c,
                            correct = when (type) {
                                QType.SINGLE -> setOf(q.a)
                                QType.MULTI -> q.m.toSet()
                                QType.NUMERIC, QType.ORDER, QType.MATCH -> emptySet()
                            },
                            numeric = q.n,
                            tolerance = q.tol,
                            unit = q.u,
                            explanation = q.e,
                            partners = q.r,
                            circuit = q.fig?.let(Circuit::parse),
                        )
                    },
                )
            }.sortedBy { it.number }
            val guide = guideJson?.let { json.decodeFromString(GuideDef.serializer(), it).sections }.orEmpty()
            return ContentLibrary(topics, guide)
        }

        fun load(context: Context): ContentLibrary {
            val assets = context.assets
            val files = assets.list("content").orEmpty().filter { it.endsWith(".json") && it.first().isDigit() }.sorted()
            val topicJsons = files.map { name -> assets.open("content/$name").bufferedReader().use { it.readText() } }
            val guide = assets.open("content/guide.json").bufferedReader().use { it.readText() }
            return parse(topicJsons, guide)
        }
    }
}
