package com.feundation.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.feundation.app.data.Answer
import com.feundation.app.data.Question
import com.feundation.app.ui.theme.FeColors
import com.feundation.app.ui.theme.corner

/** Tapping the steps numbers them. Once told, they stand in their right order, each with the place it was given. */
@Composable
internal fun OrderArea(q: Question, order: List<Int>, answer: Answer?, revealed: Boolean, onChoose: (Int) -> Unit) {
    val given = answer?.order.orEmpty()
    Hint(if (revealed) "The right order" else "Tap in order, from first to last. Tap again to take one out.")
    (if (revealed) q.choices.indices.toList() else order).forEach { orig ->
        val place = given.indexOf(orig).takeIf { it >= 0 }?.plus(1)
        val right = place == orig + 1
        ArrangeRow(
            state = when {
                revealed && right -> ChoiceState.CORRECT
                revealed && place != null -> ChoiceState.WRONG
                revealed || place == null -> ChoiceState.NEUTRAL
                else -> ChoiceState.SELECTED
            },
            description = if (revealed) null else place?.let { "Number $it" } ?: "Not placed",
            onClick = if (revealed) null else ({ onChoose(orig) }),
            leading = { Place(if (revealed) orig + 1 else place) },
        ) {
            RichText(q.choices[orig], style = MaterialTheme.typography.bodyLarge)
            if (revealed && place != null && !right) Text("You put this at $place", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Each choice opens the list of what it can be matched with. Once told, it shows its right partner and the wrong one it was given. */
@Composable
internal fun MatchArea(q: Question, order: List<Int>, answer: Answer?, revealed: Boolean, onMatch: (Int, Int?) -> Unit) {
    val given = answer?.pairs.orEmpty()
    Hint(if (revealed) "The right pairs" else "Tap each line to pick its match")
    q.choices.forEachIndexed { i, choice ->
        var open by remember(q.id) { mutableStateOf(false) }
        val partner = given[i]
        Box {
            ArrangeRow(
                state = when {
                    revealed && partner == i -> ChoiceState.CORRECT
                    revealed && partner != null -> ChoiceState.WRONG
                    revealed || partner == null -> ChoiceState.NEUTRAL
                    else -> ChoiceState.SELECTED
                },
                description = null,
                onClick = if (revealed) null else ({ open = true }),
                trailing = { if (!revealed) Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.padding(end = 12.dp)) },
            ) {
                RichText(choice, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                val shown = if (revealed) q.partners[i] else partner?.let { q.partners[it] } ?: "Choose"
                RichText(if (revealed || partner != null) "**$shown**" else shown, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
                if (revealed && partner != null && partner != i) {
                    RichText("You chose: ${q.partners[partner]}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                order.forEach { p ->
                    val user = given.entries.firstOrNull { it.value == p && it.key != i }?.key
                    DropdownMenuItem(
                        text = {
                            Column {
                                RichText(q.partners[p], style = MaterialTheme.typography.bodyLarge)
                                if (user != null) RichText("Now with: ${q.choices[user]}", style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        onClick = {
                            onMatch(i, p)
                            open = false
                        },
                    )
                }
                if (partner != null) {
                    DropdownMenuItem(text = { Text("Clear") }, onClick = {
                        onMatch(i, null)
                        open = false
                    })
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Place(number: Int?) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (number == null) Color.Transparent else scheme.primary,
        contentColor = scheme.onPrimary,
        border = if (number == null) BorderStroke(2.dp, scheme.outline) else null,
        modifier = Modifier.padding(horizontal = 12.dp).size(28.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { if (number != null) Text("$number", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ArrangeRow(
    state: ChoiceState,
    description: String?,
    onClick: (() -> Unit)?,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val (container, onContainer, border) = choiceColors(state)
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val fill by animateColorAsState(container, spec, label = "arrange")
    val line by animateColorAsState(border, spec, label = "arrangeBorder")
    Surface(
        color = fill,
        contentColor = onContainer,
        shape = corner(20.dp),
        border = BorderStroke(if (state == ChoiceState.NEUTRAL) 1.dp else 2.dp, line),
        modifier = Modifier.fillMaxWidth().clip(corner(20.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { if (description != null) stateDescription = description },
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Column(Modifier.weight(1f)) { content() }
            trailing()
            when (state) {
                ChoiceState.CORRECT -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Correct", tint = FeColors.extended.success, modifier = Modifier.padding(horizontal = 12.dp))
                ChoiceState.WRONG -> Icon(Icons.Outlined.Cancel, contentDescription = "Incorrect", tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp))
                else -> {}
            }
        }
    }
}
