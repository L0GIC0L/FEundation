package com.feundation.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.feundation.app.data.Rating
import com.feundation.app.data.Srs
import com.feundation.app.data.UserData
import com.feundation.app.data.today
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.BackTopBar
import com.feundation.app.ui.components.CardLabel
import com.feundation.app.ui.components.EmptyState
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.SectionHeader
import com.feundation.app.ui.components.TopicBadge
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.expressive.TabPages
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.stackShape
import com.feundation.app.ui.motion.decorativeMotion
import com.feundation.app.ui.motion.entrance
import com.feundation.app.ui.theme.corner

@Composable
fun CardsScreen(vm: AppViewModel, nav: NavController) {
    val user by vm.user.collectAsStateWithLifecycle()
    AppPage("Flashcards") { pad ->
        TwoPane(
            modifier = Modifier.padding(pad),
            firstFraction = 0.5f,
            first = { DeckList(vm, nav, user) },
            second = { Forecast(user) },
            single = { DeckList(vm, nav, user) },
        )
    }
}

@Composable
private fun DeckList(vm: AppViewModel, nav: NavController, user: UserData) {
    val content = LocalContent.current
    val t = today()
    val all = remember(user, content) { Srs.buildQueue(content.allCards, user, t) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item {
            AppCard(Modifier.arriving(0), MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.padding(20.dp).fillMaxWidth()) {
                    Text("Today's review", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val due = Srs.dueCount(content.allCards, user, t)
                    Text("$due due · ${all.size - due} new (limit ${user.newCardsPerDay}/day)", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.startCards("Daily review", all); nav.navigate(Routes.CARD_SESSION) }, enabled = all.isNotEmpty()) {
                        Text(if (all.isEmpty()) "All caught up" else "Start ${all.size} cards")
                    }
                }
            }
        }
        item { SectionHeader("Decks") }
        itemsIndexed(content.topics, key = { _, topic -> topic.id }) { i, topic ->
            val due = Srs.dueCount(topic.cards, user, t)
            val fresh = Srs.newCount(topic.cards, user)
            AppCard(if (i < 6) Modifier.arriving(i + 1) else Modifier, shape = stackShape(i, content.topics.size)) {
                Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TopicBadge(topic.id, topic.number, size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(topic.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${topic.cards.size} cards · $due due · $fresh new", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.padding(start = 76.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val queue = Srs.buildQueue(topic.cards, user, t)
                    FilledTonalButton(onClick = { vm.startCards(topic.short, queue); nav.navigate(Routes.CARD_SESSION) }, enabled = queue.isNotEmpty()) {
                        Text(if (queue.isEmpty()) "Done" else "Study ${queue.size}")
                    }
                    TextButton(onClick = { vm.startCards("${topic.short} · cram", topic.cards.shuffled()); nav.navigate(Routes.CARD_SESSION) }) { Text("Cram all") }
                }
            }
        }
    }
}

/** Upcoming due cards for the next two weeks. */
@Composable
private fun Forecast(user: UserData) {
    val content = LocalContent.current
    val t = today()
    val counts = (0..13).map { d -> user.cardStates.count { (id, s) -> content.cardsById.containsKey(id) && (if (d == 0) s.due <= t else s.due == t + d) } }
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    val learned = user.cardStates.count { content.cardsById.containsKey(it.key) }
    val filled by entrance(MaterialTheme.motionScheme.slowSpatialSpec())
    val mature = user.cardStates.count { content.cardsById.containsKey(it.key) && it.value.interval >= 21 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard {
            Column(Modifier.padding(20.dp)) {
                CardLabel("Collection", Icons.Outlined.Style)
                Spacer(Modifier.height(8.dp))
                Text("$learned of ${content.allCards.size} cards started · $mature mature (21+ day interval)", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { (learned.toFloat() / content.allCards.size.coerceAtLeast(1) * filled).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), gapSize = 0.dp, drawStopIndicator = {})
            }
        }
        AppCard {
            Column(Modifier.padding(20.dp)) {
                CardLabel("Due forecast", Icons.Outlined.CalendarMonth)
                Text("Cards scheduled per day for the next two weeks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                counts.forEachIndexed { d, c ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(if (d == 0) "Today" else "+${d}d", style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 52.dp))
                        LinearProgressIndicator(progress = { (c.toFloat() / max * filled).coerceIn(0f, 1f) }, modifier = Modifier.weight(1f).height(10.dp), gapSize = 0.dp, drawStopIndicator = {})
                        Text("$c", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 36.dp))
                    }
                }
            }
        }
        Text(
            "Rate honestly: Again if you blanked, Hard if it took effort, Good if you recalled it, Easy if it was instant. The scheduler spaces each card out so you see it just before you'd forget.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun CardSessionScreen(vm: AppViewModel, nav: NavController) {
    val session by vm.cards.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val content = LocalContent.current
    val close: () -> Unit = {
        vm.endCards()
        nav.popBackStack()
    }
    BackHandler { close() }
    val s = session
    Scaffold(topBar = {
        BackTopBar(
            title = s?.let { if (it.done) it.title else "${it.title} · ${it.position + 1}/${it.queue.size}" } ?: "Flashcards",
            onBack = close,
        )
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when {
                s == null -> EmptyState(Icons.Outlined.Style, "No cards", "Nothing to review right now.")
                s.done -> EmptyState(
                    Icons.Outlined.EmojiEvents,
                    "Session complete",
                    "${s.reviewed} reviews · ${s.again} marked Again. Come back tomorrow for the next batch.",
                ) { Button(onClick = close) { Text("Done") } }
                else -> {
                    val card = s.current!!
                    val t = today()
                    val state = user.cardStates[card.id]
                    Column(
                        Modifier.widthIn(max = 640.dp).fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val gone by animateFloatAsState(s.position.toFloat() / s.queue.size, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "session")
                        LinearProgressIndicator(progress = { gone.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), gapSize = 0.dp, drawStopIndicator = {})
                        Spacer(Modifier.height(12.dp))
                        // Each card is one of its own: turned back, the next one would show its answer on the way.
                        TabPages(s.position, Modifier.weight(1f)) { at ->
                            val shown = s.queue.getOrNull(at) ?: return@TabPages
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(content.topic(shown.topicId)?.title.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(8.dp))
                                FlipCard(front = shown.front, back = shown.back, flipped = if (at == s.position) s.flipped else at < s.position, onFlip = vm::flipCard, modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        if (!s.flipped) {
                            Button(onClick = vm::flipCard, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Show answer") }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Rating.entries.forEach { r ->
                                    val label = r.name.lowercase().replaceFirstChar { it.uppercase() }
                                    val sub = Srs.label(state, r, t)
                                    val mod = Modifier.weight(1f).height(64.dp)
                                    when (r) {
                                        Rating.AGAIN -> OutlinedButton(onClick = { vm.rateCard(r) }, modifier = mod) { RateLabel(label, sub) }
                                        Rating.GOOD -> Button(onClick = { vm.rateCard(r) }, modifier = mod) { RateLabel(label, sub) }
                                        else -> FilledTonalButton(onClick = { vm.rateCard(r) }, modifier = mod) { RateLabel(label, sub) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RateLabel(label: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun FlipCard(front: String, back: String, flipped: Boolean, onFlip: () -> Unit, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, if (decorativeMotion()) MaterialTheme.motionScheme.slowSpatialSpec() else snap(), label = "flip")
    val showingBack = rotation > 90f
    Surface(
        shape = corner(28.dp),
        onClick = onFlip,
        modifier = modifier.fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12 * density
            }
            .semantics { contentDescription = if (flipped) "Answer side. Tap to flip back." else "Question side. Tap to reveal answer." },
        color = if (showingBack) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(
            Modifier.fillMaxSize().padding(24.dp).graphicsLayer { rotationY = if (showingBack) 180f else 0f },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(if (showingBack) "ANSWER" else "QUESTION", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                RichText(
                    if (showingBack) back else front,
                    style = (if (showingBack) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall).copy(textAlign = TextAlign.Center),
                )
            }
        }
    }
}
