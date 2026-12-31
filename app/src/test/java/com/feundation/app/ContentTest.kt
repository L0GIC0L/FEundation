package com.feundation.app

import com.feundation.app.data.ContentLibrary
import com.feundation.app.data.QType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Guards the study content: structure, ids, and answer keys. */
class ContentTest {
    companion object {
        lateinit var lib: ContentLibrary

        @BeforeClass
        @JvmStatic
        fun load() {
            val dir = File("src/main/assets/content")
            val topics = dir.listFiles { f -> f.name.endsWith(".json") && f.name.first().isDigit() }!!
                .sortedBy { it.name }.map { it.readText() }
            lib = ContentLibrary.parse(topics, File(dir, "guide.json").readText())
        }
    }

    @Test
    fun allSeventeenKnowledgeAreasInSpecOrder() {
        assertEquals(17, lib.topics.size)
        assertEquals((1..17).toList(), lib.topics.map { it.number })
    }

    @Test
    fun specRangesMatchNcees() {
        // NCEES FE Electrical and Computer CBT spec, effective July 2020.
        val expected = mapOf(
            "math" to (11 to 17), "prob" to (4 to 6), "ethics" to (4 to 6), "econ" to (5 to 8),
            "materials" to (4 to 6), "circuits" to (11 to 17), "linsys" to (5 to 8), "signals" to (5 to 8),
            "electronics" to (7 to 11), "power" to (8 to 12), "em" to (4 to 6), "controls" to (6 to 9),
            "comms" to (5 to 8), "networks" to (4 to 6), "digital" to (8 to 12), "compsys" to (5 to 8),
            "software" to (4 to 6),
        )
        lib.topics.forEach { t -> assertEquals(t.id, expected[t.id], t.minQ to t.maxQ) }
    }

    @Test
    fun idsAreUnique() {
        val q = lib.allQuestions.map { it.id }
        val c = lib.allCards.map { it.id }
        assertEquals(q.size, q.toSet().size)
        assertEquals(c.size, c.toSet().size)
    }

    @Test
    fun everyQuestionHasAValidAnswerKey() {
        lib.allQuestions.forEach { q ->
            assertTrue(q.stem, q.explanation.isNotBlank())
            assertTrue(q.stem, q.subtopic in lib.topic(q.topicId)!!.subtopics)
            when (q.type) {
                QType.SINGLE -> {
                    assertEquals(q.stem, 1, q.correct.size)
                    assertTrue(q.stem, q.choices.size >= 2 && q.correct.all { it in q.choices.indices })
                }
                QType.MULTI -> assertTrue(q.stem, q.correct.isNotEmpty() && q.correct.all { it in q.choices.indices })
                QType.ORDER -> assertTrue(q.stem, q.choices.size >= 3 && q.choices.toSet().size == q.choices.size)
                QType.MATCH -> assertTrue(
                    q.stem,
                    q.choices.size >= 3 && q.partners.size >= q.choices.size && q.choices.toSet().size == q.choices.size && q.partners.toSet().size == q.partners.size,
                )
                QType.NUMERIC -> assertTrue(q.stem, q.numeric != null && q.tolerance > 0)
            }
        }
    }

    @Test
    fun everyTopicHasEnoughMaterial() {
        lib.topics.forEach { t ->
            assertTrue(t.id, t.questions.size >= 10)
            assertTrue(t.id, t.cards.size >= 10)
            assertTrue(t.id, t.notes.isNotEmpty())
            assertTrue(t.id, t.formulas.isNotEmpty())
            // a mock exam must be able to draw the upper end of the spec range
            assertTrue(t.id, t.questions.size >= t.maxQ * 110 / 154)
            // and the next ones without asking the same again
            assertTrue(t.id, t.questions.size >= t.maxQ * 3)
        }
    }

    @Test
    fun guideLoads() {
        assertTrue(lib.guide.size >= 4)
    }
}
