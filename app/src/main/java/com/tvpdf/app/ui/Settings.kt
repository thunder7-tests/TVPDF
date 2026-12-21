package com.tvpdf.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpdf.app.AppViewModel
import com.tvpdf.app.Screen

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    var note by remember { mutableStateOf("") }
    val first = remember { FocusRequester() }
    BackHandler { vm.screen = Screen.Home }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = TextMain)
        Spacer(Modifier.height(6.dp))
        SettingRow("Default zoom", if (s.fitPage) "Fit page" else "Fit width", Modifier.focusRequester(first)) { s.setFitPage(!s.fitPage) }
        SettingRow("Page transition", if (s.fade) "Fade" else "None") { s.setFade(!s.fade) }
        SettingRow("Keep screen awake while reading", if (s.keepAwake) "On" else "Off") { s.setKeepAwake(!s.keepAwake) }
        SettingRow("Clear recent files", "") { vm.clearRecents(); note = "Recent files cleared." }
        SettingRow("Clear cache", "") { vm.clearCache(); note = "Cache cleared." }
        if (note.isNotEmpty()) Text(note, color = Accent, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        Text("TVPDF 1.0", color = TextDim, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingRow(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TvCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleMedium, color = Accent)
        }
    }
}
