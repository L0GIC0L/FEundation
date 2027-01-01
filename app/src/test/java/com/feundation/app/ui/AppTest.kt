package com.feundation.app.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.feundation.app.data.AccentColor
import com.feundation.app.data.Analytics
import com.feundation.app.data.Corners
import com.feundation.app.data.PaletteStyle
import com.feundation.app.data.QStat
import com.feundation.app.data.QType
import com.feundation.app.data.QuizMode
import com.feundation.app.data.ThemeMode
import com.feundation.app.data.UiPrefs
import com.feundation.app.ui.adaptive.Fold
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app with a made-up student. With -Proborazzi.test.record=true it leaves pictures in src/test/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AppTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var model: AppViewModel

    private val builtIn = UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)

    private fun await(condition: () -> Boolean) = compose.waitUntil(20_000) { shadowOf(Looper.getMainLooper()).idle(); condition() }

    private fun open(prefs: UiPrefs = builtIn, fold: Fold = Fold()) {
        // A factory of its own: the usual one keeps the Application of the first test for all of them.
        model = ViewModelProvider(compose.activity, viewModelFactory { initializer { AppViewModel(compose.activity.application) } })[AppViewModel::class.java]
        await { model.ready.value && model.look.value != null }
        val student = sampleStudent(model.content.value!!)
        model.update { student.copy(look = it.look) }
        model.changeLook { prefs }
        await { model.user.value == student.copy(look = prefs) }
        compose.setContent { FeApp(model, fold) }
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onAllNodesWithText(text).onFirst().performClick()
        compose.waitForIdle()
    }

    /** A tab's name can be a title on the page too; the tab comes after it. */
    private fun tab(name: String) {
        compose.onAllNodesWithText(name).onLast().performClick()
        compose.waitForIdle()
    }

    private fun settings(page: String? = null) {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitForIdle()
        if (page != null) tap(page)
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun picture(name: String) = captureScreenRoboImage("src/test/screenshots/$name.png")

    /** A right answer and a wrong one are on show at the end. */
    private fun answerWrongly() {
        val q = model.content.value!!.allQuestions.first { it.type == QType.SINGLE && it.stem.length < 90 }
        compose.runOnUiThread { model.startQuiz("Quick 10", "quiz", QuizMode.PRACTICE, listOf(q)); model.choose(q.choices.indices.first { it !in q.correct }); model.check() }
    }

    @Test fun stepsArePutInOrderAndPairsMatched() {
        open()
        val all = model.content.value!!.allQuestions
        val steps = all.first { it.type == QType.ORDER && it.topicId == "networks" && it.choices.size == 4 }
        val pairs = all.first { it.type == QType.MATCH && it.topicId == "digital" }
        tap("Quick 10")
        compose.runOnUiThread { model.startQuiz("Both kinds", "quiz", QuizMode.PRACTICE, listOf(steps, pairs)) }
        compose.waitForIdle()
        for (i in listOf(0, 2, 1)) tap(steps.choices[i])
        compose.onNodeWithText("Check").assertIsNotEnabled()
        picture("light-order")
        tap(steps.choices[3])
        tap("Check")
        compose.onNodeWithText("You put this at 3").assertExists()
        picture("light-order-told")
        compose.runOnUiThread { model.next() }
        compose.waitForIdle()
        tap(pairs.choices[0])
        picture("light-match-menu")
        tap(pairs.partners[0])
        tap(pairs.choices[1])
        tap(pairs.partners[2])
        picture("light-match")
        compose.runOnUiThread { model.match(1, 1); model.match(2, 2); model.match(3, 3); model.check() }
        compose.waitForIdle()
        picture("light-match-told")
        assertEquals(true, model.user.value.questionStats[pairs.id]?.lastCorrect)
        assertEquals(false, model.user.value.questionStats[steps.id]?.lastCorrect)
    }

    @Test fun slowAnswersArePracticedAgainstTheClock() {
        open()
        val slow = model.content.value!!.allQuestions.filter { it.subtopic == "Phasors" }
        model.update { u -> u.copy(questionStats = u.questionStats + slow.associate { it.id to QStat(seen = 1, correct = 1, lastCorrect = true, timeMs = 250_000) }) }
        compose.waitForIdle()
        tab("Practice")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Five against the clock"))
        picture("light-pace")
        tap("Five against the clock")
        assertEquals(5, model.quiz.value!!.questions.size)
        compose.onNodeWithContentDescription("left for this question", substring = true).assertExists()
        picture("light-pace-quiz")
    }

    @Test fun weakSpotsArePracticed() {
        open()
        tab("Practice")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Practice weak spots"))
        picture("light-weak")
        tap("Practice weak spots")
        val spots = Analytics.weakSpots(model.content.value!!, model.user.value).map { it.subtopic }
        assertTrue(model.quiz.value!!.questions.all { it.subtopic in spots })
    }

    @Test fun theNewCalculatorsShowTheirResults() {
        open()
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Calculators"))
        tap("Calculators")
        for ((tool, result) in listOf("Truth table and K-map" to "Simplest: F = AB + A′C", "Op-amp gain" to "-4.7", "Second-order step" to "Underdamped", "Transformer and per unit" to "500 Ω")) {
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(tool))
            tap(tool)
            compose.onAllNodesWithText(result).onFirst().assertExists()
            picture("light-tool-${tool.take(4).lowercase().trim()}")
            back()
        }
    }

    @Test fun theWidgetStartsTenQuestionsButNotOverAnOpenQuiz() {
        open()
        compose.runOnUiThread { model.askQuickQuiz() }
        await { model.quiz.value != null && !model.quickQuiz.value }
        compose.onNodeWithText("Quick 10").assertIsDisplayed()
        val first = model.quiz.value!!
        assertEquals(10, first.questions.size)
        compose.runOnUiThread { model.askQuickQuiz() }
        await { !model.quickQuiz.value }
        compose.waitForIdle()
        assertEquals(first.id, model.quiz.value?.id)
    }

    private fun tour(name: String, prefs: UiPrefs) {
        open(prefs)
        picture("$name-home")
        for (tab in listOf("Learn", "Practice", "Cards", "Progress")) {
            tab(tab)
            picture("$name-${tab.lowercase()}")
        }
        tab("Home")
        settings()
        picture("$name-settings")
        tap("Look")
        picture("$name-look")
        back()
        tap("Study")
        picture("$name-study")
        back()
        back()
        tap("Quick 10")
        answerWrongly()
        compose.waitForIdle()
        picture("$name-quiz")
    }

    @Test fun light() = tour("light", builtIn)

    @Test fun dark() = tour("dark", builtIn.copy(theme = ThemeMode.DARK))

    @Test fun another() = tour("another", UiPrefs(theme = ThemeMode.DARK, dynamicColor = false, pureBlack = true, accent = AccentColor.RED, palette = PaletteStyle.PLAYFUL, corners = Corners.SHARP))

    @Test
    fun settingsChangeTheLookAndAreKept() {
        open()
        settings("Look")
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        compose.onNodeWithText("Sharp").performScrollTo().performClick()
        compose.waitForIdle()
        val wanted = builtIn.copy(theme = ThemeMode.DARK, corners = Corners.SHARP)
        assertEquals(wanted, model.look.value)
        await { model.user.value.look == wanted }
    }

    @Test
    fun accentsWaitForDynamicColorToGoOff() {
        open(UiPrefs(theme = ThemeMode.LIGHT))
        settings("Look")
        compose.onNodeWithContentDescription("Teal").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Dynamic color").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Teal").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(AccentColor.TEAL, model.look.value!!.accent)
    }

    @Test
    fun theSearchFindsASettingAndChangesIt() {
        open()
        settings("Search settings")
        compose.onNode(hasSetTextAction()).performTextInput("reduce mot")
        compose.onNodeWithText("Reduce motion").performClick()
        compose.waitForIdle()
        assertTrue(model.look.value!!.reduceMotion)
        picture("light-search")
    }

    @Test
    fun theDailyGoalFollowsItsSlider() {
        open()
        settings("Study")
        compose.onNodeWithContentDescription("Daily question goal").performSemanticsAction(SemanticsActions.SetProgress) { it(52f) }
        await { model.user.value.dailyGoal == 50 }
        compose.onNodeWithText("50 questions").assertExists()
    }

    @Test
    fun theResetsAskFirstAndKeepToTheirOwn() {
        open()
        val answered = model.user.value.questionStats
        settings("Backup and reset")
        compose.onNodeWithText("Reset look and motion").performScrollTo().performClick()
        compose.onNode(hasText("Reset") and hasClickAction()).performClick()
        await { model.user.value.look == UiPrefs() }
        assertEquals(answered, model.user.value.questionStats)
        model.changeLook { copy(corners = Corners.SHARP) }
        compose.onNodeWithText("Reset progress").performScrollTo().performClick()
        compose.onNode(hasText("Reset") and hasClickAction()).performClick()
        await { model.user.value.questionStats.isEmpty() }
        assertEquals(Corners.SHARP, model.look.value!!.corners)
        await { model.user.value.look.corners == Corners.SHARP }
    }

    @Test
    fun backGoesThroughSettingsToHome() {
        open()
        settings("Motion")
        picture("light-motion")
        back()
        compose.onNodeWithText("Search settings").assertIsDisplayed()
        back()
        compose.onNodeWithText("Focus next").assertExists()
    }

    /** Leaves the results of a quiz with one wrong answer on show, started from the practice tab. */
    private fun finishAQuiz() {
        tab("Practice")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Retry"))
        tap("Retry")
        answerWrongly()
        compose.waitForIdle()
        tap("Finish")
        compose.onNodeWithText("0 of 1 correct").assertIsDisplayed()
        // It is saved in the background.
        await { model.user.value.sessions.any { it.title == "Quick 10" } }
        compose.waitForIdle()
    }

    @Test
    fun aFinishedQuizShowsItsResultsAndGoesBackToWhereItBegan() {
        open()
        finishAQuiz()
        tap("Done")
        compose.onNodeWithText("0 of 1 correct").assertDoesNotExist()
        compose.onNodeWithText("Build a quiz").assertExists()
    }

    @Test
    fun missedQuestionsAreTriedAgainFromTheResults() {
        open()
        finishAQuiz()
        tap("Retry 1 missed")
        compose.onNodeWithText("Retry missed").assertIsDisplayed()
        compose.onNodeWithText("1 of 1").assertIsDisplayed()
        back()
    }

    /** Presses back in a quiz and picks [choice] from what it offers. */
    private fun leaveQuiz(choice: String) {
        back()
        compose.onNodeWithText("Leave this session?").assertIsDisplayed()
        tap(choice)
    }

    @Test
    fun aMockExamGoesOnWhereItWasPutAside() {
        open()
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Half · 55"))
        tap("Half · 55")
        val exam = model.quiz.value!!
        compose.runOnUiThread { model.goTo(6); model.toggleFlag() }
        compose.waitForIdle()
        back()
        picture("light-leave")
        tap("Save for later")
        await { model.user.value.unfinished.size == 1 }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Half mock exam"))
        compose.onNodeWithText("0 of 55 answered", substring = true).assertExists()
        picture("light-unfinished")
        tap("Continue")
        val again = model.quiz.value!!
        assertEquals(exam.questions, again.questions)
        assertEquals(exam.choiceOrder, again.choiceOrder)
        assertEquals(6, again.index)
        assertEquals(setOf(6), again.flagged)
        leaveQuiz("Finish now")
        await { model.user.value.unfinished.isEmpty() }
        compose.onNodeWithText("0 of 55 correct").assertIsDisplayed()
    }

    /** Draws one line on the scratchpad through [points], in dp. */
    private fun stroke(vararg points: Pair<Int, Int>) {
        compose.onNodeWithTag("scratchpad").performTouchInput {
            fun at(p: Pair<Int, Int>) = Offset(p.first * density, p.second * density)
            down(at(points.first()))
            points.toList().zipWithNext { a, b ->
                for (i in 1..6) moveTo(at(a) + (at(b) - at(a)) * (i / 6f))
            }
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun drawingsAreErasedUndoneAndKeptWithASavedExam() {
        open()
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Half · 55"))
        tap("Half · 55")
        compose.onNodeWithContentDescription("Scratchpad").performClick()
        compose.waitForIdle()
        // A source, a resistor and a wire back; "V = I R" and a decimal point.
        stroke(60 to 200, 60 to 120, 130 to 120, 140 to 105, 155 to 135, 170 to 105, 185 to 135, 200 to 105, 210 to 120, 280 to 120, 280 to 300, 60 to 300, 60 to 232)
        stroke(44 to 200, 76 to 200)
        stroke(52 to 212, 68 to 212)
        stroke(60 to 360, 72 to 390, 84 to 360)
        stroke(100 to 370, 120 to 370)
        stroke(100 to 380, 120 to 380)
        stroke(140 to 360, 140 to 390)
        stroke(160 to 390, 160 to 360, 176 to 362, 178 to 372, 160 to 376, 180 to 390)
        stroke(200 to 390)
        val sketch = model.scratch.getValue(model.quiz.value!!.current.id)
        assertEquals(9, sketch.strokes.size)
        assertEquals(1, sketch.strokes.last().points.size)
        picture("light-scratchpad")
        compose.onNodeWithContentDescription("Eraser").performClick()
        stroke(140 to 350, 200 to 375)
        picture("light-scratchpad-erased")
        assertTrue(sketch.strokes.size in 6..7)
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        assertEquals(9, sketch.strokes.size)
        compose.onNodeWithContentDescription("Close scratchpad").performClick()
        leaveQuiz("Save for later")
        await { model.user.value.unfinished.size == 1 }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Continue"))
        tap("Continue")
        val again = model.scratch.getValue(model.quiz.value!!.current.id)
        assertEquals(sketch.strokes.map { it.text }, again.strokes.map { it.text })
        leaveQuiz("Discard")
    }

    @Test
    fun aQuestionShowsItsCircuit() {
        open()
        tap("Quick 10")
        val drawn = model.content.value!!.topicsById.getValue("circuits").questions.filter { it.circuit != null }
        compose.runOnUiThread { model.startQuiz("Circuits", "quiz", QuizMode.PRACTICE, drawn.take(3)) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Drawing of the circuit in the question").assertIsDisplayed()
        picture("light-circuit")
        val amplifier = model.content.value!!.topicsById.getValue("electronics").questions.first { it.stem.startsWith("A difference amplifier") }
        compose.runOnUiThread { model.startQuiz("Circuits", "quiz", QuizMode.PRACTICE, listOf(amplifier)) }
        compose.waitForIdle()
        picture("light-circuit-amplifier")
        leaveQuiz("Discard")
    }

    @Test
    fun anUnfinishedQuizIsKeptWhenTheAppStopsAndCanBeDiscarded() {
        open()
        tap("Quick 10")
        compose.runOnUiThread { model.keepQuiz() }
        compose.waitForIdle()
        assertTrue(model.user.value.unfinished.isEmpty()) // Nothing answered yet.
        answerWrongly()
        compose.runOnUiThread { model.keepQuiz() }
        await { model.user.value.unfinished.size == 1 }
        compose.waitForIdle()
        leaveQuiz("Discard")
        await { model.user.value.unfinished.isEmpty() }
        compose.onNodeWithText("Focus next").assertExists()
    }

    @Test
    fun aFinishedQuizOpensToItsKnowledgeAreas() {
        open()
        finishAQuiz()
        tap("Done")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("0/1 correct", substring = true))
        tap("Quick 10")
        compose.onNodeWithText("per question", substring = true).assertExists()
        compose.onNodeWithText("0/1").assertExists()
        picture("light-history")
    }

    @Test
    fun withReducedMotionEverythingIsThereAtOnce() {
        open(builtIn.copy(reduceMotion = true))
        compose.mainClock.autoAdvance = false
        compose.onAllNodesWithText("Progress").onLast().performClick()
        repeat(4) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Readiness").assertIsDisplayed()
        compose.onAllNodesWithText("48%").onFirst().assertIsDisplayed()
        picture("light-reduced")
    }

    @Test
    @Config(qualifiers = "w841dp-h701dp-xhdpi")
    fun cardsKeepClearOfAHingeInTheMiddle() {
        // 841 dp at two pixels each, with a hinge of 20 pixels.
        val hinge = Rect(831f, 0f, 851f, 1402f)
        open(fold = Fold(book = true, hinge = hinge))
        fun sides(left: String, right: String) {
            val l = compose.onNodeWithText(left).fetchSemanticsNode().boundsInWindow
            val r = compose.onNodeWithText(right).fetchSemanticsNode().boundsInWindow
            assertTrue("$left $l", l.right <= hinge.left)
            assertTrue("$right $r", r.left >= hinge.right)
        }
        sides("Today", "Mock exam")
        picture("book-home")
        tab("Progress")
        sides("Readiness", "Score trend")
        tab("Home")
        settings("Look")
        picture("book-look")
    }

    @Test
    @Config(qualifiers = "w701dp-h841dp-xhdpi")
    fun settingsKeepClearOfAHingeAcross() {
        val hinge = Rect(0f, 831f, 1402f, 851f)
        open(fold = Fold(tabletop = true, hinge = hinge))
        settings("Look")
        val rows = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().maxOf { it.boundsInWindow.top }
        assertTrue("$rows", rows >= hinge.bottom)
        picture("tabletop-look")
    }
}
