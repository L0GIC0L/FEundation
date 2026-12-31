package com.feundation.app

import com.feundation.app.data.Answer
import com.feundation.app.data.Backup
import com.feundation.app.data.Calc
import com.feundation.app.data.QStat
import com.feundation.app.data.CardState
import com.feundation.app.data.Complex
import com.feundation.app.data.ContentLibrary
import com.feundation.app.data.QType
import com.feundation.app.data.Question
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.Rating
import com.feundation.app.data.Srs
import com.feundation.app.data.UserData
import com.feundation.app.data.drop
import com.feundation.app.data.keep
import com.feundation.app.data.saved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LogicTest {
    private fun numeric(value: Double, tol: Double = 0.02) = Question(
        id = "x", topicId = "t", subtopic = "s", difficulty = 1, type = QType.NUMERIC, stem = "q",
        choices = emptyList(), correct = emptySet(), numeric = value, tolerance = tol, unit = "", explanation = "e",
    )

    @Test
    fun numericGradingUsesRelativeTolerance() {
        val q = numeric(12.16, 0.01)
        assertTrue(QuizEngine.isCorrect(q, Answer(text = "12.2")))
        assertTrue(QuizEngine.isCorrect(q, Answer(text = " 12.1 ")))
        assertFalse(QuizEngine.isCorrect(q, Answer(text = "12.5")))
        assertFalse(QuizEngine.isCorrect(q, Answer(text = "abc")))
        assertTrue(QuizEngine.isCorrect(numeric(-0.94), Answer(text = "−0.94")))
        assertTrue(QuizEngine.isCorrect(numeric(17908.0, 0.005), Answer(text = "17,900")))
    }

    @Test
    fun multiSelectNeedsExactSet() {
        val q = Question("m", "t", "s", 1, QType.MULTI, "q", listOf("a", "b", "c"), setOf(0, 2), null, 0.0, "", "e")
        assertTrue(QuizEngine.isCorrect(q, Answer(selected = setOf(0, 2))))
        assertFalse(QuizEngine.isCorrect(q, Answer(selected = setOf(0))))
        assertFalse(QuizEngine.isCorrect(q, Answer(selected = setOf(0, 1, 2))))
    }

    @Test
    fun mockExamFollowsSpecWeights() {
        val dir = File("src/main/assets/content")
        val lib = ContentLibrary.parse(
            dir.listFiles { f -> f.name.first().isDigit() }!!.sortedBy { it.name }.map { it.readText() },
            null,
        )
        val exam = QuizEngine.mockExam(lib, UserData(), 110, Random(1))
        assertEquals(110, exam.size)
        assertEquals(110, exam.map { it.id }.toSet().size)
        val perTopic = exam.groupingBy { it.topicId }.eachCount()
        lib.topics.forEach { t ->
            val n = perTopic[t.id] ?: 0
            assertTrue("${t.id}: $n", n in (t.minQ - 2)..t.maxQ)
        }
    }

    @Test
    fun srsIntervalsGrow() {
        val day = 1000L
        var s: CardState? = null
        s = Srs.schedule(s, Rating.GOOD, day)
        assertEquals(day + 1, s.due)
        s = Srs.schedule(s, Rating.GOOD, s.due)
        assertEquals(3, s.interval)
        val before = s.interval
        s = Srs.schedule(s, Rating.GOOD, s.due)
        assertTrue(s.interval > before)
        val lapsed = Srs.schedule(s, Rating.AGAIN, s.due)
        assertEquals(0, lapsed.interval)
        assertTrue(lapsed.ease < s.ease)
    }

    @Test
    fun complexArithmetic() {
        val r = Complex(3.0, 4.0) * Complex(1.0, -2.0)
        assertEquals(11.0, r.re, 1e-9)
        assertEquals(-2.0, r.im, 1e-9)
        val p = Complex(-2.0, 2.0)
        assertEquals(135.0, p.angleDeg, 1e-9)
        val back = Complex.polar(5.0, 53.130102354)
        assertEquals(3.0, back.re, 1e-6)
        assertEquals(4.0, back.im, 1e-6)
    }

    @Test
    fun twosComplement() {
        val r = Calc.convertBase("-20", 10, 8)!!
        assertEquals("EC", r.hex)
        assertEquals("1110 1100", r.bin)
        assertEquals(-20L, r.signed)
        assertEquals(183L, Calc.convertBase("B7", 16, 8)!!.value)
    }

    @Test
    fun econFactorsMatchTables() {
        val f = Calc.econ(10.0, 5)
        assertEquals(0.2638, f.ap, 1e-4)
        assertEquals(3.7908, f.pa, 1e-4)
        assertEquals(6.1051, f.fa, 1e-4)
    }

    @Test
    fun truthTable() {
        val t = Calc.truthTable("AB + A'C")
        assertEquals(listOf('A', 'B', 'C'), t.vars)
        assertEquals(listOf(1, 3, 6, 7), t.minterms)
        assertEquals(listOf(0, 1), Calc.truthTable("A'B + A'B'").minterms)
        assertEquals(listOf(1, 2), Calc.truthTable("A ^ B").minterms)
    }

    @Test
    fun engineeringNotation() {
        assertEquals("4.7 mA", Calc.eng(0.0047, "A"))
        assertEquals("1.592 kHz", Calc.eng(1591.55, "Hz"))
    }

    @Test
    fun backupRoundTrips() {
        val user = UserData(
            examDate = 20_500,
            dailyGoal = 35,
            questionStats = mapOf("math-q-1" to QStat(seen = 3, correct = 2, lastCorrect = true)),
            bookmarks = setOf("power-q-9"),
            cardStates = mapOf("em-c-2" to CardState(interval = 6, due = 20_400)),
        )
        assertEquals(user, Backup.decode(Backup.encode(user)))
    }

    @Test
    fun backupRejectsOtherFiles() {
        assertNull(Backup.decode("{\"hello\": 1}"))
        assertNull(Backup.decode("not json"))
        assertNull(Backup.decode("{\"app\":\"other\",\"version\":1,\"exportedAt\":0,\"data\":{}}"))
    }

    private val library = ContentLibrary.parse(File("src/main/assets/content").listFiles { f -> f.name.first().isDigit() }!!.sortedBy { it.name }.map { it.readText() }, null)

    @Test
    fun aSavedTestStopsItsClockAndKeepsEverything() {
        val qs = library.allQuestions.take(4)
        val start = QuizEngine.newSession("Test", "test", QuizMode.TEST, qs, 60_000, Random(3)).copy(startedAt = 1_000, shownAt = 1_000)
        val session = start.copy(index = 2, answers = mapOf(0 to Answer(setOf(1)), 1 to Answer(text = "4.2")), flagged = setOf(1), timeSpent = mapOf(0 to 500L), shownAt = 6_000)
        val saved = session.saved(now = 11_000)
        assertEquals(10_000L, saved.elapsedMs)
        assertEquals(50_000L, saved.remainingMs)
        assertEquals(2, saved.answered)
        val user = Backup.decode(Backup.encode(UserData().keep(saved).keep(saved)))!!
        val again = user.unfinished.single().resume(library, now = 1_000_000)!!
        assertEquals(12_000L, again.elapsed(1_002_000))
        assertEquals(session.questions, again.questions)
        assertEquals(session.choiceOrder, again.choiceOrder)
        assertEquals(session.answers, again.answers)
        assertEquals(session.flagged, again.flagged)
        assertEquals(mapOf(0 to 500L, 2 to 5_000L), again.timeSpent)
        assertEquals(session.id, again.id)
        assertTrue(user.drop(session.id).unfinished.isEmpty())
    }

    @Test
    fun aSavedQuizLeavesOutQuestionsThatAreGone() {
        val qs = library.allQuestions.take(4)
        val saved = QuizEngine.newSession("Quiz", "quiz", QuizMode.PRACTICE, qs).copy(index = 2, answers = mapOf(1 to Answer(setOf(0)), 3 to Answer(setOf(1))), checked = setOf(1, 3)).saved()
        val again = saved.copy(questions = saved.questions.toMutableList().also { it[1] = "gone" }).resume(library)!!
        assertEquals(listOf(qs[0], qs[2], qs[3]), again.questions)
        assertEquals(1, again.index)
        assertEquals(mapOf(2 to Answer(setOf(1))), again.answers)
        assertEquals(setOf(2), again.checked)
        assertNull(saved.copy(questions = saved.questions.map { "gone" }).resume(library))
    }
}
