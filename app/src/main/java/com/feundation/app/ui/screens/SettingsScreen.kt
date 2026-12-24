package com.feundation.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.UiPrefs
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.components.ConfirmDialog
import com.feundation.app.ui.components.ExamDateDialog
import com.feundation.app.ui.components.TimeDialog
import com.feundation.app.ui.components.bottomInsets
import com.feundation.app.ui.settings.SettingsActions
import com.feundation.app.ui.settings.SettingsPages
import com.feundation.app.ui.settings.settingsPages
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavController) {
    val user by vm.user.collectAsStateWithLifecycle()
    val look by vm.look.collectAsStateWithLifecycle()
    /** The page that is open, if any. */
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showResetLook by rememberSaveable { mutableStateOf(false) }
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
    val pages = settingsPages(
        look ?: return, user,
        SettingsActions(
            look = vm::changeLook,
            study = vm::update,
            examDate = { showDate = true },
            reminder = { on ->
                if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else vm.setReminder(on, user.reminderHour, user.reminderMinute)
            },
            reminderTime = { showTime = true },
            backUp = { exportLauncher.launch("feundation-backup-${LocalDate.now()}.json") },
            restore = { showRestore = true },
            resetLook = { showResetLook = true },
            resetProgress = { showReset = true },
        ),
    )
    Box(Modifier.fillMaxSize()) {
        SettingsPages(pages, open, onOpen = { open = it }, onBack = { nav.popBackStack() })
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(bottomInsets))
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
    if (showResetLook) {
        ConfirmDialog(
            title = "Reset look and motion?",
            body = "Puts colors, contrast, corners and motion back to their defaults. Your study settings and progress stay.",
            confirm = "Reset",
            onDismiss = { showResetLook = false },
            onConfirm = {
                vm.changeLook { UiPrefs() }
                showResetLook = false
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
