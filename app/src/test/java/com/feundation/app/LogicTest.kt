package com.feundation.app

import com.feundation.app.data.Answer
import com.feundation.app.data.Analytics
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
import com.feundation.app.data.Topic
import com.feundation.app.data.saved
import com.feundation.app.data.Rating
import com.feundation.app.data.Srs
import com.feundation.app.data.UserData
import com.feundation.app.data.drop
import com.feundation.app.data.keep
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

    private val steps = Question("o", "t", "s", 1, QType.ORDER, "q", listOf("a", "b", "c"), emptySet(), null, 0.0, "", "e")
    private val pairs = Question("p", "t", "s", 1, QType.MATCH, "q", listOf("a", "b"), emptySet(), null, 0.0, "", "e", partners = listOf("A", "B", "C"))

    @Test
    fun orderNeedsEveryStepInItsPlace() {
        val all = Answer().ordered(1).ordered(0).ordered(2)
        assertFalse(QuizEngine.isCorrect(steps, all))
        // Taking one out closes the gap it leaves.
        val mended = all.ordered(1).ordered(2).ordered(1)
        assertFalse(QuizEngine.isCorrect(steps, mended))
        assertTrue(QuizEngine.isCorrect(steps, mended.ordered(2)))
        assertFalse(Answer().ordered(0).isEmpty)
        assertFalse(QuizEngine.isComplete(steps, Answer().ordered(0)))
        assertTrue(QuizEngine.isComplete(steps, all))
    }

    @Test
    fun aPartnerBelongsToOneChoiceAtATime() {
        val a = Answer().paired(0, 1).paired(1, 1)
        assertEquals(mapOf(1 to 1), a.pairs)
        assertFalse(QuizEngine.isCorrect(pairs, a))
        assertTrue(QuizEngine.isCorrect(pairs, a.paired(0, 0)))
        assertTrue(a.paired(1, null).isEmpty)
    }

    @Test
    fun allPartnersAreShuffledAndSurviveBeingPutAside() {
        val s = QuizEngine.newSession("t", "quiz", QuizMode.TEST, listOf(pairs, steps))
        assertEquals(listOf(0, 1, 2), s.choiceOrder[0].sorted())
        val saved = s.copy(answers = mapOf(0 to Answer().paired(0, 2), 1 to Answer().ordered(2))).saved()
        val topic = Topic("t", 1, "T", "T", 1, 1, listOf("s"), "", emptyList(), emptyList(), emptyList(), listOf(pairs, steps))
        val back = saved.resume(ContentLibrary(listOf(topic), emptyList()))!!
        assertEquals(s.choiceOrder, back.choiceOrder)
        assertEquals(mapOf(0 to 2), back.answers.getValue(0).pairs)
        assertEquals(listOf(2), back.answers.getValue(1).order)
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
    fun simplestFormMatchesTheTable() {
        fun simplest(e: String) = Calc.minimalSop(Calc.truthTable(e))
        assertEquals("A + B", simplest("A + A'B"))
        assertEquals("AB + A′C", simplest("AB + A'C + BC"))
        assertEquals("0", simplest("AA'"))
        assertEquals("1", simplest("A + A'"))
        assertEquals("A", simplest("AB + AB'"))
        // For every function of three variables the result has the same table; four are sampled.
        fun check(n: Int, bits: Int) {
            val rows = (0 until (1 shl n)).map { m -> List(n) { k -> m shr (n - 1 - k) and 1 == 1 } to (bits shr m and 1 == 1) }
            val table = Calc.TruthTable("ABCD".take(n).toList(), rows)
            val text = Calc.minimalSop(table)
            if (text == "0" || text == "1") return assertEquals(if (text == "0") 0 else 1 shl n, table.minterms.size)
            for ((vars, out) in rows) {
                val got = text.split(" + ").any { term -> Regex("([A-D])(′?)").findAll(term).all { vars["ABCD".indexOf(it.groupValues[1])] == it.groupValues[2].isEmpty() } }
                assertEquals("$text at $vars", out, got)
            }
        }
        (0 until 256).forEach { check(3, it) }
        (0 until 65536 step 257).forEach { check(4, it) }
    }

    @Test
    fun karnaughNeighborsDifferInOneBit() {
        for (n in 2..4) {
            val map = Calc.karnaugh(n)
            assertEquals((0 until (1 shl n)).toSet(), map.flatten().toSet())
            for (line in map + map.first().indices.map { c -> map.map { it[c] } }) for (i in line.indices) if (line.size > 1) assertEquals(1, (line[i] xor line[(i + 1) % line.size]).countOneBits())
        }
        assertEquals(listOf(0, 1, 3, 2), Calc.karnaugh(3).first())
    }

    @Test
    fun newCalculatorsMatchWorkedExamples() {
        val inv = Calc.opAmp(true, 10e3, 47e3, 0.2, 1e6)
        assertEquals(-0.94, inv.vOut, 1e-9)
        assertEquals(1e6 / 5.7, inv.bandwidth!!, 1e-6)
        assertEquals(10.0, Calc.opAmp(false, 10e3, 90e3, 1.0, null).gain, 1e-9)
        val s = Calc.step(0.5, 4.0)
        assertEquals(16.30, s.overshoot!!, 0.01)
        assertEquals(2.0, s.settling!!, 1e-9)
        assertEquals(0.9069, s.peakTime!!, 1e-4)
        assertEquals(listOf(-1.0, -4.0), Calc.step(1.25, 2.0).poles.map { it.re })
        assertNull(Calc.step(1.0, 2.0).overshoot)
        val t = Calc.transformer(10e3, 2400.0, 240.0, 5.0)
        assertEquals(500.0, t.referred, 1e-9)
        assertEquals(41.67, t.i2, 0.01)
        val pu = Calc.perUnit(100e6, 230e3, 52.9)
        assertEquals(529.0, pu.zBase, 1e-9)
        assertEquals(0.1, pu.zPu, 1e-12)
        assertEquals(10 * 251.02, pu.fault, 0.1)
    }

    @Test
    fun weakSpotsNeedEnoughWrongAnswers() {
        val dir = java.io.File("src/main/assets/content")
        val lib = ContentLibrary.parse(listOf(java.io.File(dir, "06_circuits.json").readText()), null)
        val topic = lib.topics.single()
        val questions = topic.questions.filter { it.subtopic == "Phasors" }
        fun user(wrong: Int, of: Int) = UserData(questionStats = questions.take(of).withIndex().associate { (i, q) -> q.id to QStat(seen = 1, correct = if (i < wrong) 0 else 1, lastCorrect = i >= wrong) })
        assertTrue(Analytics.weakSpots(lib, user(2, 2)).isEmpty())
        assertTrue(Analytics.weakSpots(lib, user(0, 5)).isEmpty())
        val spot = Analytics.weakSpots(lib, user(2, 5)).single()
        assertEquals("Phasors" to 3, spot.subtopic to spot.right)
    }

    @Test
    fun slowSpotsAreRightButTakeLong() {
        val lib = ContentLibrary.parse(listOf(File("src/main/assets/content/06_circuits.json").readText()), null)
        val questions = lib.topics.single().questions.filter { it.subtopic == "Phasors" }.take(5)
        fun user(minutes: Int, wrong: Int = 0) = UserData(
            questionStats = questions.withIndex().associate { (i, q) -> q.id to QStat(seen = 2, correct = 2, lastCorrect = i >= wrong, timeMs = 2 * minutes * 60_000L) },
        )
        assertTrue(Analytics.slowSpots(lib, user(3)).isEmpty())
        assertTrue(Analytics.slowSpots(lib, user(4, wrong = 2)).isEmpty())
        assertEquals(4 * 60_000L, Analytics.slowSpots(lib, user(4)).single().averageMs)
        // A question left open overnight does not count in full.
        assertEquals(10 * 60_000L, Analytics.slowSpots(lib, user(600)).single().averageMs)
    }

    @Test
    fun theClockOfAQuestionStopsOnceChecked() {
        val s = QuizEngine.newSession("t", "review", QuizMode.PRACTICE, listOf(steps, pairs), paceMs = QuizEngine.PACE_MS).copy(shownAt = 1_000, timeSpent = mapOf(0 to 500L))
        assertEquals(2_500L, s.onCurrent(3_000))
        assertEquals(500L, s.copy(checked = setOf(0)).onCurrent(3_000))
        assertEquals(1, s.slowerThan(400))
        assertEquals(QuizEngine.PACE_MS, s.saved().paceMs)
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
