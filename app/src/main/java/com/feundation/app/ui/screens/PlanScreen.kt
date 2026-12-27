package com.feundation.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Analytics
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.ExamDateDialog
import com.feundation.app.ui.components.formatDay
import com.feundation.app.ui.expressive.arriving
import kotlin.math.roundToInt

@Composable
fun PlanScreen(vm: AppViewModel, nav: NavController) {
    val content = LocalContent.current
    val user by vm.user.collectAsStateWithLifecycle()
    val t = today()
    var showDate by rememberSaveable { mutableStateOf(false) }
    val plan = remember(user, content) { Analytics.studyPlan(content, user, t) }

    AppPage("Study plan", onBack = { nav.popBackStack() }) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(330.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(pad).fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AppCard(Modifier.arriving(0), MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(20.dp).fillMaxWidth()) {
                        val exam = user.examDate
                        Text(
                            if (exam != null) "Exam ${formatDay(exam)} · ${plan.size} weeks" else "No exam date — planning for 12 weeks",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        val onCard = MaterialTheme.colorScheme.onPrimaryContainer
                        OutlinedButton(
                            onClick = { showDate = true },
                            border = BorderStroke(1.dp, onCard.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = onCard),
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text(if (exam == null) "Set exam date" else "Change date") }
                        Spacer(Modifier.height(12.dp))
                        Text("Study hours per week: ${user.hoursPerWeek}", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = user.hoursPerWeek.toFloat(),
                            onValueChange = { v -> vm.update { it.copy(hoursPerWeek = v.roundToInt()) } },
                            valueRange = 2f..30f,
                            steps = 27,
                        )
                        Text(
                            "Hours are split by exam weight and boosted for weak areas; the plan re-balances as your mastery changes. Final weeks are reserved for mock exams and review.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            items(plan, key = { it.index }) { week ->
                // Anchor to "weeks before the exam" so a checked week stays checked as days pass.
                val exam = user.examDate ?: (t + 84)
                val key = "e$exam-k${(exam - week.startDay + 6) / 7}"
                val done = key in user.planDone
                AppCard {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Week ${week.index + 1}" + if (week.isReview) " · Review" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (done) TextDecoration.LineThrough else null,
                                )
                                Text("Starts ${formatDay(week.startDay, "MMM d")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Checkbox(checked = done, onCheckedChange = { checked ->
                                vm.update { u -> u.copy(planDone = if (checked) u.planDone + key else u.planDone - key) }
                            })
                        }
                        week.topics.forEach { pt ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Text(pt.topic.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("${"%.1f".format(pt.hours).removeSuffix(".0")} h", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        week.tasks.forEach { task ->
                            Text("• $task", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (showDate) {
        ExamDateDialog(user.examDate, onDismiss = { showDate = false }) {
            vm.setExamDate(it)
            showDate = false
        }
    }
}
