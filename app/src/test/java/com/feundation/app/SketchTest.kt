package com.feundation.app

import com.feundation.app.data.Backup
import com.feundation.app.data.Point
import com.feundation.app.data.SavedQuiz
import com.feundation.app.data.Sketch
import com.feundation.app.data.Stroke
import com.feundation.app.data.QuizMode
import com.feundation.app.data.UserData
import com.feundation.app.data.keep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SketchTest {
    private val line = listOf(Point(10f, 10f), Point(50f, 10f), Point(50f, 40.5f))

    @Test
    fun aLineIsReadBackAsItWasSaved() {
        assertEquals("100,100 400,0 0,305", Stroke(line).text)
        assertEquals(line, Stroke.read(Stroke(line).text)!!.points)
        assertEquals(listOf(Point(3.2f, 4f)), Stroke.read(Stroke(listOf(Point(3.2f, 4f))).text)!!.points)
        assertNull(Stroke.read(""))
        assertNull(Stroke.read("1,2 x"))
    }

    @Test
    fun pointsOnTopOfEachOtherAreKeptOnce() {
        assertEquals(listOf(Point(0f, 0f), Point(1f, 0f)), Stroke(listOf(Point(0f, 0f), Point(0.3f, 0f), Point(1f, 0f), Point(1f, 0.5f))).points)
    }

    @Test
    fun theEraserTouchesLinesBetweenTheirPoints() {
        val stroke = Stroke(line)
        assertTrue(stroke.touches(Point(30f, 18f), 10f))
        assertFalse(stroke.touches(Point(30f, 25f), 10f))
        assertFalse(stroke.touches(Point(0f, 30f), 10f))
        assertTrue(Stroke(listOf(Point(5f, 5f))).touches(Point(8f, 5f), 10f))
    }

    @Test
    fun everyChangeCanBeUndone() {
        val sketch = Sketch()
        assertFalse(sketch.canUndo)
        sketch.draw(line)
        sketch.draw(listOf(Point(1f, 1f)))
        val (first, second) = sketch.strokes
        sketch.erase(setOf(first))
        assertEquals(listOf(second), sketch.strokes)
        sketch.clear()
        assertTrue(sketch.canUndo)
        sketch.undo()
        assertEquals(listOf(second), sketch.strokes)
        sketch.undo()
        assertEquals(listOf(first, second), sketch.strokes)
        sketch.undo()
        sketch.undo()
        assertFalse(sketch.canUndo)
    }

    @Test
    fun aSavedDrawingLosesItsLastLineFirst() {
        val sketch = Sketch(listOf(Stroke(line), Stroke(line)))
        sketch.undo()
        assertEquals(1, sketch.strokes.size)
    }

    @Test
    fun aBackupHoldsTheDrawings() {
        val quiz = SavedQuiz(id = 1, title = "Mock", kind = "mock", mode = QuizMode.TEST, questions = listOf("a"), choiceOrder = listOf(listOf(0)), sketches = mapOf("a" to listOf(Stroke(line).text)))
        assertEquals(quiz, Backup.decode(Backup.encode(UserData().keep(quiz)))!!.unfinished.single())
    }
}
