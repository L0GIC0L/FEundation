package com.feundation.app

import com.feundation.app.data.AccentColor
import com.feundation.app.data.Backup
import com.feundation.app.data.Contrast
import com.feundation.app.data.Corners
import com.feundation.app.data.MotionSpeed
import com.feundation.app.data.MotionStyle
import com.feundation.app.data.PaletteStyle
import com.feundation.app.data.ThemeMode
import com.feundation.app.data.UiPrefs
import com.feundation.app.data.UserData
import com.feundation.app.data.UserDataSerializer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream

/** The look lives in the same document as the progress, so reading it must never cost the progress. */
class LookTest {
    private fun read(json: String) = runBlocking { UserDataSerializer.readFrom(json.byteInputStream()) }
    private fun kept(user: UserData) = runBlocking { read(ByteArrayOutputStream().also { UserDataSerializer.writeTo(user, it) }.toString()) }

    private val chosen = UiPrefs(
        theme = ThemeMode.DARK, dynamicColor = false, pureBlack = true, accent = AccentColor.CUSTOM, customHue = 75f, palette = PaletteStyle.MONO,
        contrast = Contrast.HIGH, corners = Corners.SHARP, motion = MotionStyle.SMOOTH, motionSpeed = MotionSpeed.FAST, reduceMotion = true,
    )

    @Test
    fun remembersEverySetting() {
        assertEquals(chosen, kept(UserData(look = chosen)).look)
        assertEquals(chosen, Backup.decode(Backup.encode(UserData(look = chosen)))!!.look)
    }

    @Test
    fun takesOverTheThemeOfEarlierVersions() {
        assertEquals(UiPrefs(), read("{}").look)
        assertEquals(UiPrefs(theme = ThemeMode.DARK, dynamicColor = false), read("""{"themeMode":2,"dynamicColor":false}""").look)
    }

    @Test
    fun canGoBackToTheDefaultsAfterTakingOverATheme() {
        val old = read("""{"themeMode":2,"dynamicColor":false,"dailyGoal":35}""")
        assertEquals(UiPrefs(), kept(old.copy(look = UiPrefs())).look)
    }

    @Test
    fun aChoiceItDoesNotKnowCostsNothingElse() {
        val user = read("""{"dailyGoal":35,"bookmarks":["power-q-9"],"look":{"palette":"NEON","corners":"SHARP"}}""")
        assertEquals(UserData(dailyGoal = 35, bookmarks = setOf("power-q-9"), look = UiPrefs(corners = Corners.SHARP)), user)
    }
}
