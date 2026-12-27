package com.feundation.app.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.feundation.app.data.AccentColor
import com.feundation.app.data.Contrast
import com.feundation.app.data.Corners
import com.feundation.app.data.MotionSpeed
import com.feundation.app.data.MotionStyle
import com.feundation.app.data.PaletteStyle
import com.feundation.app.data.ThemeMode
import com.feundation.app.data.UiPrefs
import com.feundation.app.data.UserData
import com.feundation.app.ui.components.formatDay

/** One setting. The search looks through [title] and [words]. */
internal class SettingRow(val title: String, val words: String, val content: @Composable () -> Unit)

internal class SettingGroup(val title: String?, val rows: List<SettingRow>)

/**
 * One page of Settings: groups of rows, under a [preview] that shows what they do. [turn] is how far
 * round the color wheel the page's colors are from the theme's own.
 */
internal class SettingPage(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val turn: Float,
    val preview: (@Composable () -> Unit)? = null,
    val groups: List<SettingGroup>,
)

/** What the rows ask of the screen they are on. */
internal class SettingsActions(
    val look: (UiPrefs.() -> UiPrefs) -> Unit,
    val study: ((UserData) -> UserData) -> Unit,
    val examDate: () -> Unit,
    val reminder: (Boolean) -> Unit,
    val reminderTime: () -> Unit,
    val backUp: () -> Unit,
    val restore: () -> Unit,
    val resetLook: () -> Unit,
    val resetProgress: () -> Unit,
)

private class Rows(private val act: SettingsActions) {
    val list = mutableListOf<SettingRow>()

    fun row(title: String, words: String = "", content: @Composable () -> Unit) {
        list += SettingRow(title, words, content)
    }

    fun switch(title: String, subtitle: String?, icon: ImageVector, on: Boolean, set: UiPrefs.(Boolean) -> UiPrefs) =
        row(title, subtitle.orEmpty()) { SwitchRow(title, subtitle, icon, on) { v -> act.look { set(v) } } }

    fun <T> choice(
        title: String, icon: ImageVector, options: List<T>, current: T, label: (T) -> String,
        subtitle: String? = null, icons: List<ImageVector>? = null, set: UiPrefs.(T) -> UiPrefs,
    ) = row(title, subtitle.orEmpty() + " " + options.joinToString(" ", transform = label)) {
        ChoiceRow(title, subtitle, icon, options.map(label), options.indexOf(current), icons) { i -> act.look { set(options[i]) } }
    }

    fun slider(title: String, icon: ImageVector, value: Int, range: IntRange, step: Int, unit: String, set: UserData.(Int) -> UserData) =
        row(title, unit) { SliderRow(title, icon, value, range, step, unit) { v -> act.study { it.set(v) } } }

    fun action(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) = row(title, subtitle.orEmpty()) { ActionRow(title, subtitle, icon, onClick) }
}

/** Every page with the current values, built again whenever one of them changes. */
internal fun settingsPages(p: UiPrefs, user: UserData, act: SettingsActions): List<SettingPage> {
    fun group(title: String? = null, build: Rows.() -> Unit) = SettingGroup(title, Rows(act).apply(build).list)
    // Wallpaper colors came with Android 12.
    val hasWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return listOf(
        SettingPage(
            "study", "Study", "Exam date, daily goals and the reminder", Icons.Rounded.School, 0f,
            groups = listOf(
                group("Exam") { action("Exam date", user.examDate?.let { formatDay(it) } ?: "Not set", Icons.Rounded.CalendarMonth, act.examDate) },
                group("Every day") {
                    slider("Daily question goal", Icons.Rounded.Flag, user.dailyGoal, 5..100, 5, "questions") { copy(dailyGoal = it) }
                    slider("New flashcards per day", Icons.Rounded.Style, user.newCardsPerDay, 0..50, 5, "cards") { copy(newCardsPerDay = it) }
                },
                group("Reminder") {
                    row("Daily study reminder", "notification") { SwitchRow("Daily study reminder", "Skipped once you hit your goal", Icons.Rounded.Notifications, user.reminderEnabled, onChange = act.reminder) }
                    action("Reminder time", "%02d:%02d".format(user.reminderHour, user.reminderMinute), Icons.Rounded.Schedule, act.reminderTime)
                },
            ),
        ),
        SettingPage(
            "look", "Look", "Theme, colors, contrast and corners", Icons.Rounded.Palette, 112f, { LookPreview() },
            listOf(
                group("Color") {
                    choice("Theme", Icons.Rounded.BrightnessMedium, ThemeMode.entries, p.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                        icons = listOf(Icons.Rounded.BrightnessMedium, Icons.Rounded.LightMode, Icons.Rounded.DarkMode)) { copy(theme = it) }
                    if (hasWallpaper) switch("Dynamic color", "Colors from your wallpaper", Icons.Rounded.Wallpaper, p.dynamicColor) { copy(dynamicColor = it) }
                    row("Accent color", AccentColor.entries.joinToString(" ") { it.label } + " hue") {
                        AccentRow(p.accent, p.customHue, enabled = !(p.dynamicColor && hasWallpaper), onPick = { a -> act.look { copy(accent = a) } }, onHue = { h -> act.look { copy(customHue = h) } })
                    }
                    choice("Palette", Icons.Rounded.ColorLens, PaletteStyle.entries, p.palette, PaletteStyle::label, "How colorful everything is. Right and wrong answers keep their green and red.") { copy(palette = it) }
                    choice("Contrast", Icons.Rounded.Contrast, Contrast.entries, p.contrast, Contrast::label) { copy(contrast = it) }
                    switch("Pure black", "Black background in the dark theme", Icons.Rounded.InvertColors, p.pureBlack) { copy(pureBlack = it) }
                },
                group("Shapes") { choice("Corners", Icons.Rounded.RoundedCorner, Corners.entries, p.corners, Corners::label) { copy(corners = it) } },
            ),
        ),
        SettingPage(
            "motion", "Motion", "Springs, their speed, and less of it all", Icons.Rounded.Animation, 45f, { MotionPreview(p) },
            listOf(
                group {
                    choice("Movement", Icons.Rounded.Gesture, MotionStyle.entries, p.motion, MotionStyle::label, "Springs that overshoot, or glide to a stop") { copy(motion = it) }
                    choice("Speed", Icons.Rounded.Speed, MotionSpeed.entries, p.motionSpeed, MotionSpeed::label) { copy(motionSpeed = it) }
                    switch("Reduce motion", "Turns off everything that moves only for its looks", Icons.Rounded.Animation, p.reduceMotion) { copy(reduceMotion = it) }
                },
            ),
        ),
        SettingPage(
            "data", "Backup and reset", "Save your progress, bring it back, or start afresh", Icons.Rounded.Backup, 20f,
            groups = listOf(
                group("Backup") {
                    action("Back up progress", "Saves everything to a file in any folder you choose. Do this before uninstalling or switching phones.", Icons.Rounded.Backup, act.backUp)
                    action("Restore from backup", "Replaces this device's progress and settings with a backup file", Icons.Rounded.Restore, act.restore)
                },
                group("Reset") {
                    action("Reset look and motion", "Back to the defaults. Your study settings and progress stay.", Icons.Rounded.SettingsBackupRestore, act.resetLook)
                    action("Reset progress", "Clears answers, flashcard schedules, notes, bookmarks and history. Settings stay.", Icons.Rounded.DeleteForever, act.resetProgress)
                },
                group("About") {
                    val about = "Progress is stored on this device and included in Android backup. Content follows the NCEES FE Electrical and Computer specification (July 2020). Always confirm current exam policies at ncees.org. FEundation is an independent study aid, not affiliated with or endorsed by NCEES."
                    row("About the content", about) { RowFrame("About the content", about, Icons.Rounded.Info) }
                },
            ),
        ),
    )
}
