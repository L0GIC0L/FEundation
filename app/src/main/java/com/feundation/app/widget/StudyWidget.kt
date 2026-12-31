package com.feundation.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.feundation.app.FeApp
import com.feundation.app.MainActivity
import com.feundation.app.R
import com.feundation.app.data.Analytics
import com.feundation.app.data.UserData
import com.feundation.app.data.day
import com.feundation.app.data.today
import kotlinx.coroutines.flow.first

/** What the widget says. */
data class StudyDay(val daysLeft: Long?, val answered: Int, val goal: Int, val streak: Int) {
    val met: Boolean get() = answered >= goal
    val part: Float get() = if (goal <= 0) 1f else (answered.toFloat() / goal).coerceIn(0f, 1f)

    companion object {
        fun of(user: UserData, day: Long) = StudyDay(user.examDate?.minus(day), user.day(day).answered, user.dailyGoal, Analytics.streak(user, day))
    }
}

/** The days to the exam, today's goal and the streak on the home screen. */
class StudyWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(THIN, SQUARE, THIN_WIDE, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = (context.applicationContext as FeApp).repository.data
        val first = data.first()
        provideContent {
            val user by data.collectAsState(first)
            GlanceTheme { StudyWidgetContent(StudyDay.of(user, today())) }
        }
    }

    companion object {
        val THIN = DpSize(110.dp, 48.dp)
        val SQUARE = DpSize(110.dp, 118.dp)
        val THIN_WIDE = DpSize(230.dp, 48.dp)
        val WIDE = DpSize(230.dp, 118.dp)

        fun open(context: Context, quick: Boolean = false): Intent = Intent(context, MainActivity::class.java)
            .setAction(if (quick) MainActivity.QUICK_QUIZ else Intent.ACTION_VIEW)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

@Composable
internal fun StudyWidgetContent(day: StudyDay) {
    val size = LocalSize.current
    val wide = size.width >= StudyWidget.WIDE.width
    val tall = size.height >= StudyWidget.WIDE.height
    val colors = GlanceTheme.colors
    val on = colors.onPrimaryContainer
    Row(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(colors.primaryContainer).cornerRadius(28.dp)
            .padding(horizontal = 18.dp, vertical = if (tall) 10.dp else 4.dp).clickable(actionStartActivity(StudyWidget.open(LocalContext.current))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            Countdown(day.daysLeft, tall, wide, on)
            if (tall && !wide) {
                Spacer(GlanceModifier.height(4.dp))
                Today(day, on)
            }
        }
        if (wide) {
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Today(day, on)
                if (tall) {
                    Spacer(GlanceModifier.height(8.dp))
                    QuickQuiz()
                }
            }
        }
    }
}

@Composable
private fun Countdown(days: Long?, tall: Boolean, wide: Boolean, on: ColorProvider) {
    val small = TextStyle(on, 13.sp)
    when {
        days == null -> {
            Text("FEundation", style = TextStyle(on, 18.sp, FontWeight.Bold), maxLines = 1)
            Text("Set your exam date", style = small, maxLines = 2)
        }
        days > 0 && tall -> {
            Text("$days", style = TextStyle(on, if (wide) 44.sp else 32.sp, FontWeight.Bold), maxLines = 1)
            Text(if (days == 1L) "day until the FE" else "days until the FE", style = small, maxLines = 1)
        }
        days > 0 -> Text(if (days == 1L) "1 day" else "$days days", style = TextStyle(on, 22.sp, FontWeight.Bold), maxLines = 1)
        else -> Text(if (days == 0L) "Exam day!" else "Exam passed", style = TextStyle(on, 20.sp, FontWeight.Bold), maxLines = 2)
    }
}

@Composable
private fun Today(day: StudyDay, on: ColorProvider) {
    val colors = GlanceTheme.colors
    Text(if (day.met) "Goal met: ${day.answered}" else "${day.answered} of ${day.goal} today", style = TextStyle(on, 14.sp, FontWeight.Medium), maxLines = 1)
    Spacer(GlanceModifier.height(4.dp))
    LinearProgressIndicator(day.part, GlanceModifier.fillMaxWidth().height(6.dp), colors.primary, colors.surface)
    if (LocalSize.current.width >= StudyWidget.WIDE.width) {
        Spacer(GlanceModifier.height(4.dp))
        Text(if (day.streak > 0) "${day.streak}-day streak" else "No streak yet", style = TextStyle(on, 12.sp), maxLines = 1)
    }
}

@Composable
private fun QuickQuiz() {
    val colors = GlanceTheme.colors
    Row(
        GlanceModifier.fillMaxWidth().height(40.dp).cornerRadius(20.dp).background(colors.primary).clickable(actionStartActivity(StudyWidget.open(LocalContext.current, quick = true))),
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(R.drawable.ic_stat_bolt), null, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(colors.onPrimary))
        Spacer(GlanceModifier.width(6.dp))
        Text("Quick 10", style = TextStyle(colors.onPrimary, 14.sp, FontWeight.Medium), maxLines = 1)
    }
}

class StudyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StudyWidget()
}
