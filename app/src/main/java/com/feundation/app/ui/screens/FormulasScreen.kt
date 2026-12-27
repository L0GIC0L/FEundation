package com.feundation.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.feundation.app.data.Formula
import com.feundation.app.ui.LocalContent
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.RichText
import com.feundation.app.ui.components.plainText
import com.feundation.app.ui.theme.corner

@Composable
fun FormulaCard(f: Formula, topicLabel: String?, modifier: Modifier = Modifier) {
    AppCard(modifier, shape = corner(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            if (topicLabel != null) Text(topicLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(f.n, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RichText(
                f.f,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                modifier = Modifier.padding(top = 4.dp),
            )
            if (f.v.isNotBlank()) {
                RichText(f.v, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun FormulasScreen(nav: NavController) {
    val content = LocalContent.current
    var query by rememberSaveable { mutableStateOf("") }
    var topicFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val rows = remember(query, topicFilter) {
        val needle = query.trim().lowercase()
        content.topics
            .filter { topicFilter == null || it.id == topicFilter }
            .flatMap { t -> t.formulas.map { t to it } }
            .filter { (t, f) -> needle.isEmpty() || needle in "${t.title} ${f.n} ${plainText(f.f)} ${f.v}".lowercase() }
    }
    AppPage("Formula sheet", onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Clear, contentDescription = "Clear search") } },
                placeholder = { Text("Search ${content.topics.sumOf { it.formulas.size }} formulas") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = topicFilter == null, onClick = { topicFilter = null }, label = { Text("All") })
                content.topics.forEach { t ->
                    FilterChip(selected = topicFilter == t.id, onClick = { topicFilter = if (topicFilter == t.id) null else t.id }, label = { Text(t.short) })
                }
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(rows) { (t, f) -> FormulaCard(f, t.short) }
            }
        }
    }
}
