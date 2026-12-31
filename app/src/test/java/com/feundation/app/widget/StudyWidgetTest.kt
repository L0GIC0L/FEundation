package com.feundation.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import com.feundation.app.FeApp
import com.feundation.app.data.DayLog
import com.feundation.app.data.UserData
import com.feundation.app.data.today
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "xhdpi")
class StudyWidgetTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val day = 21_000L
    private val user = UserData(examDate = day + 42, dailyGoal = 20, days = mapOf(day to DayLog(answered = 12), day - 1 to DayLog(cards = 5)))

    @Test fun theDayIsWorkedOutFromTheStudyData() {
        assertEquals(StudyDay(daysLeft = 42, answered = 12, goal = 20, streak = 2), StudyDay.of(user, day))
        assertEquals(StudyDay(daysLeft = null, answered = 0, goal = 20, streak = 0), StudyDay.of(UserData(), day))
        assertEquals(1f, StudyDay(1, 30, 20, 0).part)
    }

    @Test fun aWideWidgetShowsItAllAndStartsAQuiz() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(StudyWidget.WIDE)
        provideComposable { StudyWidgetContent(StudyDay.of(user, day)) }
        for (text in listOf("42", "days until the FE", "12 of 20 today", "2-day streak", "Quick 10")) onNode(hasTextEqualTo(text)).assertExists()
        onNode(hasStartActivityClickAction(StudyWidget.open(context, quick = true))).assertExists()
        onNode(hasStartActivityClickAction(StudyWidget.open(context))).assertExists()
    }

    @Test fun theSmallestWidgetKeepsTheCountdown() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(StudyWidget.THIN)
        provideComposable { StudyWidgetContent(StudyDay.of(user, day)) }
        onNode(hasTextEqualTo("42 days")).assertExists()
        onAllNodes(hasText("today")).assertCountEquals(0)
    }

    @Test fun withoutADateItAsksForOne() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(StudyWidget.SQUARE)
        provideComposable { StudyWidgetContent(StudyDay.of(UserData(), day)) }
        onNode(hasTextEqualTo("Set your exam date")).assertExists()
    }

    /** As a launcher would draw it, from the stored data. */
    @Test fun theWidgetDrawsWhatIsStored() = runBlocking {
        val t = today()
        (context as FeApp).repository.update { UserData(examDate = t + 42, days = mapOf(t to DayLog(answered = 12), t - 1 to DayLog(answered = 3))) }
        for ((name, size) in mapOf("wide" to DpSize(300.dp, 118.dp), "square" to DpSize(150.dp, 118.dp), "thin" to DpSize(300.dp, 60.dp), "tiny" to DpSize(130.dp, 60.dp))) {
            val frame = FrameLayout(context)
            frame.addView(StudyWidget().compose(context, size = size).apply(context, frame))
            val d = context.resources.displayMetrics.density
            val w = (size.width.value * d).toInt(); val h = (size.height.value * d).toInt()
            frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            frame.layout(0, 0, w, h)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { frame.draw(Canvas(it)) }.captureRoboImage("src/test/screenshots/widget-$name.png")
            assertTrue("$name: ${texts(frame)}", texts(frame).any { "42" in it })
        }
    }

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }
}
