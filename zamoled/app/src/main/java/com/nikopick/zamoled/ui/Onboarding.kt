package com.nikopick.zamoled.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nikopick.zamoled.gen.Styles

/** First launch: pick the worlds you like, and the feed leans toward them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: (Set<String>) -> Unit) {
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 48.dp, bottom = 20.dp)) {
            Text("Welcome to", style = MaterialTheme.typography.bodyMedium, color = Muted)
            Wordmark()
            Text(
                "Pitch-black wallpapers, drawn on your phone. Pick the worlds you like and your feed will lean toward them. You can still browse everything.",
                style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(top = 12.dp, bottom = 26.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Styles.categories.forEach { category ->
                    val on = category.name in picked
                    Chip(category.label, on, { picked = if (on) picked - category.name else picked + category.name }, role = Role.Checkbox)
                }
            }
        }
        MainButton(if (picked.isEmpty()) "Show me everything" else "Continue with ${picked.size}", { onDone(picked.toSet()) }, Modifier.fillMaxWidth(), height = 56.dp)
        QuietButton("Skip", { onDone(emptySet()) }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp))
    }
}
