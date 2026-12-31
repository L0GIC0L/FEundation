package com.feundation.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.feundation.app.data.StudyRepository
import androidx.glance.appwidget.updateAll
import com.feundation.app.data.today
import com.feundation.app.reminders.ReminderWorker
import com.feundation.app.widget.StudyDay
import com.feundation.app.widget.StudyWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class FeApp : Application() {
    val repository: StudyRepository by lazy { StudyRepository(this) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // The widget follows whatever the app changes in what it shows.
        scope.launch {
            repository.data.map { StudyDay.of(it, today()) }.distinctUntilChanged().drop(1).collect { runCatching { StudyWidget().updateAll(this@FeApp) } }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ReminderWorker.CHANNEL_ID,
                getString(R.string.reminder_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
