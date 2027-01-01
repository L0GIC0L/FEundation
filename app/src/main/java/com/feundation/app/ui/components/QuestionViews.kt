package com.feundation.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.feundation.app.data.Answer
import com.feundation.app.data.QType
import com.feundation.app.data.Question
import com.feundation.app.data.QuizEngine
import com.feundation.app.ui.motion.decorativeMotion
import com.feundation.app.ui.theme.FeColors
import com.feundation.app.ui.theme.corner
import kotlin.math.abs

enum class ChoiceState { NEUTRAL, SELECTED, CORRECT, WRONG, MISSED }

fun answerText(q: Question): String = when (q.type) {
    QType.NUMERIC -> {
        val n = q.numeric ?: 0.0
        val num = if (abs(n - Math.rint(n)) < 1e-9 && abs(n) < 1e9) "%,d".format(n.toLong()) else "%,.4g".format(n).trimEnd('0').trimEnd('.')
        "$num ${q.unit}".trim() + "  (±${"%.1f".format(q.tolerance * 100).removeSuffix(".0")}%)"
    }
    QType.ORDER -> q.choices.withIndex().joinToString("  •  ") { (i, c) -> "${i + 1}. $c" }
    QType.MATCH -> q.choices.withIndex().joinToString("  •  ") { (i, c) -> "$c: ${q.partners[i]}" }
    else -> q.correct.sorted().joinToString("  •  ") { q.choices[it] }
}

/** Background, text and border. */
@Composable
internal fun choiceColors(state: ChoiceState): Triple<Color, Color, Color> {
    val ext = FeColors.extended
    val scheme = MaterialTheme.colorScheme
    return when (state) {
        ChoiceState.CORRECT -> Triple(ext.successContainer, ext.onSuccessContainer, ext.success)
        ChoiceState.MISSED -> Triple(scheme.surface, scheme.onSurface, ext.success)
        ChoiceState.WRONG -> Triple(scheme.errorContainer, scheme.onErrorContainer, scheme.error)
        // Not a container of the theme: with some accents that is the green of a right answer or the red of a wrong one.
        ChoiceState.SELECTED -> Triple(scheme.surfaceContainerHighest, scheme.onSurface, scheme.primary)
        ChoiceState.NEUTRAL -> Triple(scheme.surfaceContainer, scheme.onSurface, scheme.outlineVariant)
    }
}

@Composable
fun ChoiceItem(
    letter: Char,
    text: String,
    multi: Boolean,
    selected: Boolean,
    state: ChoiceState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ext = FeColors.extended
    val scheme = MaterialTheme.colorScheme
    val (container, content, border) = choiceColors(state)
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val fill by animateColorAsState(container, spec, label = "choice")
    val line by animateColorAsState(border, spec, label = "choiceBorder")
    val select = if (multi) Modifier.toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
    else Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    Surface(
        color = fill,
        contentColor = content,
        shape = corner(20.dp),
        border = BorderStroke(if (state == ChoiceState.NEUTRAL) 1.dp else 2.dp, line),
        modifier = Modifier.fillMaxWidth().clip(corner(20.dp)).then(select),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (multi) Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(8.dp))
            else RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(8.dp))
            Text("$letter", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
            RichText(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            when (state) {
                ChoiceState.CORRECT, ChoiceState.MISSED -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Correct answer", tint = ext.success, modifier = Modifier.padding(horizontal = 8.dp))
                ChoiceState.WRONG -> Icon(Icons.Outlined.Cancel, contentDescription = "Incorrect", tint = scheme.error, modifier = Modifier.padding(horizontal = 8.dp))
                else -> {}
            }
        }
    }
}

/** Choices (or numeric entry) for one question. `order` maps display position → original choice index. */
@Composable
fun AnswerArea(
    q: Question,
    order: List<Int>,
    answer: Answer?,
    revealed: Boolean,
    onChoose: (Int) -> Unit,
    onText: (String) -> Unit,
    onMatch: (Int, Int?) -> Unit = { _, _ -> },
    onSubmitText: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (q.type == QType.NUMERIC) {
            val text = answer?.text.orEmpty()
            val ok = QuizEngine.isCorrect(q, answer)
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                enabled = !revealed,
                singleLine = true,
                label = { Text("Your answer") },
                suffix = if (q.unit.isNotBlank()) ({ Text(q.unit) }) else null,
                isError = revealed && !ok,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmitText() }),
                supportingText = { Text(if (revealed) (if (ok) "Correct" else "Answer: ${answerText(q)}") else "Numbers only, e.g. 12.5 or 1.2e-3") },
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (q.type == QType.ORDER) {
            OrderArea(q, order, answer, revealed, onChoose)
        } else if (q.type == QType.MATCH) {
            MatchArea(q, order, answer, revealed, onMatch)
        } else {
            if (q.type == QType.MULTI) {
                Text("Select all that apply", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            order.forEachIndexed { pos, orig ->
                val selected = answer?.selected?.contains(orig) == true
                val isRight = orig in q.correct
                val state = when {
                    revealed && isRight && selected -> ChoiceState.CORRECT
                    revealed && isRight -> if (q.type == QType.MULTI) ChoiceState.MISSED else ChoiceState.CORRECT
                    revealed && selected -> ChoiceState.WRONG
                    selected -> ChoiceState.SELECTED
                    else -> ChoiceState.NEUTRAL
                }
                ChoiceItem(
                    letter = 'A' + pos,
                    text = q.choices[orig],
                    multi = q.type == QType.MULTI,
                    selected = selected,
                    state = state,
                    enabled = !revealed,
                    onClick = { onChoose(orig) },
                )
            }
        }
    }
}

@Composable
fun ExplanationCard(q: Question, correct: Boolean?, modifier: Modifier = Modifier) {
    val ext = FeColors.extended
    val scheme = MaterialTheme.colorScheme
    val (container, onContainer) = when (correct) {
        true -> ext.successContainer to ext.onSuccessContainer
        false -> scheme.errorContainer to scheme.onErrorContainer
        null -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    AppCard(modifier, container, onContainer, corner(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (correct) { true -> Icons.Outlined.CheckCircle; false -> Icons.Outlined.Cancel; null -> Icons.Outlined.Lightbulb },
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when (correct) { true -> "Correct"; false -> "Not quite"; null -> "Solution" },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            // The answer to these is shown in place, line by line.
            if (q.type != QType.ORDER && q.type != QType.MATCH) RichText("**Answer:** ${answerText(q)}", style = MaterialTheme.typography.bodyMedium)
            RichText(q.explanation, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Collapsible question with its solution — used by results, mistakes, bookmarks and search. */
@Composable
fun ReviewQuestionCard(
    q: Question,
    topicLabel: String,
    answer: Answer?,
    order: List<Int>,
    correct: Boolean?,
    bookmarked: Boolean,
    onBookmark: () -> Unit,
    modifier: Modifier = Modifier,
    startExpanded: Boolean = false,
) {
    var expanded by rememberSaveable(q.id) { mutableStateOf(startExpanded) }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "expand")
    val ext = FeColors.extended
    AppCard(modifier.then(if (decorativeMotion()) Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()) else Modifier), onClick = { expanded = !expanded }) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (correct != null) {
                    Surface(shape = CircleShape, color = if (correct) ext.success else MaterialTheme.colorScheme.error, modifier = Modifier.size(10.dp)) {}
                    Spacer(Modifier.width(8.dp))
                }
                Text(topicLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                IconButton(onClick = onBookmark) {
                    Icon(if (bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark")
                }
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.padding(end = 8.dp).rotate(turn))
            }
            RichText(q.stem, style = MaterialTheme.typography.bodyLarge, maxLines = if (expanded) Int.MAX_VALUE else 3, modifier = Modifier.padding(end = 12.dp))
            if (expanded) {
                q.circuit?.let { CircuitView(it, Modifier.padding(top = 12.dp, end = 12.dp)) }
                Spacer(Modifier.height(12.dp))
                AnswerArea(q, order, answer, revealed = true, onChoose = {}, onText = {}, modifier = Modifier.padding(end = 12.dp))
                Spacer(Modifier.height(12.dp))
                ExplanationCard(q, correct, Modifier.padding(end = 12.dp))
            }
        }
    }
}

@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Surface(color = color, contentColor = contentColor, shape = CircleShape) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}
