package com.feundation.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.components.BackTopBar
import com.feundation.app.ui.components.ConfirmDialog
import com.feundation.app.ui.components.ExamDateDialog
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TimeDialog
import com.feundation.app.ui.components.clickableRounded
import com.feundation.app.ui.components.formatDay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavController) {
    val user by vm.user.collectAsStateWithLifecycle()
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showRestore by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { snackbar.showSnackbar(vm.exportBackup(uri)) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { snackbar.showSnackbar(vm.importBackup(uri)) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setReminder(granted, user.reminderHour, user.reminderMinute)
    }
    Scaffold(
        topBar = { BackTopBar("Settings", onBack = { nav.popBackStack() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp).widthIn(max = 720.dp)) {
            SectionHeader("Exam", Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text("Exam date") },
                supportingContent = { Text(user.examDate?.let { formatDay(it) } ?: "Not set") },
                leadingContent = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                modifier = Modifier.clickableRounded { showDate = true },
            )
            ListItem(
                headlineContent = { Text("Daily question goal: ${user.dailyGoal}") },
                supportingContent = {
                    Slider(
                        value = user.dailyGoal.toFloat(),
                        onValueChange = { v -> vm.update { it.copy(dailyGoal = (v / 5).roundToInt() * 5) } },
                        valueRange = 5f..100f,
                        steps = 18,
                    )
                },
                leadingContent = { Icon(Icons.Outlined.Flag, contentDescription = null) },
            )
            ListItem(
                headlineContent = { Text("New flashcards per day: ${user.newCardsPerDay}") },
                supportingContent = {
                    Slider(
                        value = user.newCardsPerDay.toFloat(),
                        onValueChange = { v -> vm.update { it.copy(newCardsPerDay = v.roundToInt()) } },
                        valueRange = 0f..50f,
                        steps = 9,
                    )
                },
                leadingContent = { Icon(Icons.Outlined.Style, contentDescription = null) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Reminders", Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text("Daily study reminder") },
                supportingContent = { Text("At %02d:%02d · skipped once you hit your goal".format(user.reminderHour, user.reminderMinute)) },
                leadingContent = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                trailingContent = {
                    Switch(checked = user.reminderEnabled, onCheckedChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.setReminder(on, user.reminderHour, user.reminderMinute)
                    })
                },
                modifier = Modifier.clickableRounded { showTime = true },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Appearance", Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text("Theme") },
                supportingContent = {
                    SingleChoiceSegmentedButtonRow(Modifier.padding(top = 8.dp)) {
                        listOf("System", "Light", "Dark").forEachIndexed { i, label ->
                            SegmentedButton(selected = user.themeMode == i, onClick = { vm.update { it.copy(themeMode = i) } }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                        }
                    }
                },
                leadingContent = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
            )
            if (Build.VERSION.SDK_INT >= 31) {
                ListItem(
                    headlineContent = { Text("Material You dynamic color") },
                    supportingContent = { Text("Match your wallpaper colors") },
                    leadingContent = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                    trailingContent = { Switch(checked = user.dynamicColor, onCheckedChange = { on -> vm.update { it.copy(dynamicColor = on) } }) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Data", Modifier.padding(horizontal = 16.dp))
            ListItem(
                headlineContent = { Text("Back up progress") },
                supportingContent = { Text("Save everything to a file — keep it in Downloads or Google Drive") },
                leadingContent = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                modifier = Modifier.clickableRounded { exportLauncher.launch("feundation-backup-${LocalDate.now()}.json") },
            )
            ListItem(
                headlineContent = { Text("Restore from backup") },
                supportingContent = { Text("Replace this device's progress with a backup file") },
                leadingContent = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                modifier = Modifier.clickableRounded { showRestore = true },
            )
            ListItem(
                headlineContent = { Text("Reset progress") },
                supportingContent = { Text("Clears answers, flashcard schedules, notes, bookmarks and history. Settings are kept.") },
                leadingContent = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickableRounded { showReset = true },
            )
            Text(
                "Progress is stored on this device and included in Android backup. Back up before uninstalling or switching phones. Content follows the NCEES FE Electrical and Computer specification (July 2020). Always confirm current exam policies at ncees.org.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    if (showDate) {
        ExamDateDialog(user.examDate, onDismiss = { showDate = false }) {
            vm.setExamDate(it)
            showDate = false
        }
    }
    if (showTime) {
        TimeDialog(user.reminderHour, user.reminderMinute, onDismiss = { showTime = false }) { h, m ->
            vm.setReminder(user.reminderEnabled, h, m)
            showTime = false
        }
    }
    if (showRestore) {
        ConfirmDialog(
            title = "Restore from backup?",
            body = "Your current progress and settings on this device will be replaced by the file you choose.",
            confirm = "Choose file",
            onDismiss = { showRestore = false },
            onConfirm = {
                showRestore = false
                importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
            },
        )
    }
    if (showReset) {
        ConfirmDialog(
            title = "Reset all progress?",
            body = "This cannot be undone.",
            confirm = "Reset",
            onDismiss = { showReset = false },
            onConfirm = {
                vm.resetProgress()
                showReset = false
            },
        )
    }
}
