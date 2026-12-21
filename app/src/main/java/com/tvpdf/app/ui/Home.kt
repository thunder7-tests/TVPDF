package com.tvpdf.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpdf.app.AppViewModel
import com.tvpdf.app.Screen
import com.tvpdf.app.data.RecentFile

@Composable
fun HomeScreen(vm: AppViewModel, onPick: () -> Unit) {
    val recents by vm.recents.collectAsState()
    val focus = remember { FocusRequester() }
    val open: (RecentFile) -> Unit = { vm.open(Uri.parse(it.uri), it.name) }

    LaunchedEffect(recents.isEmpty()) { runCatching { focus.requestFocus() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 27.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LogoMark(56.dp)
            Spacer(Modifier.width(14.dp))
            Wordmark()
            Spacer(Modifier.weight(1f))
            TvButton("Search", Icons.Default.Search) { vm.screen = Screen.Browser(true) }
            Spacer(Modifier.width(12.dp))
            TvButton("Settings", Icons.Default.Settings) { vm.screen = Screen.Settings }
        }
        Spacer(Modifier.height(28.dp))

        if (recents.isNotEmpty()) {
            val r = recents.first()
            Text("Continue reading", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(12.dp))
            TvCard(onClick = { open(r) }, modifier = Modifier.focusRequester(focus).width(640.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    PdfTile(Modifier.size(width = 90.dp, height = 120.dp))
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text(r.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Page ${r.lastPage + 1} of ${r.pageCount}  ·  ${r.sizeBytes.fmtSize()}",
                            style = MaterialTheme.typography.bodyMedium, color = TextDim
                        )
                        Spacer(Modifier.height(12.dp))
                        ProgressBar((r.lastPage + 1f) / r.pageCount.coerceAtLeast(1), Modifier.width(380.dp))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            if (recents.size > 1) {
                Text("Recent files", style = MaterialTheme.typography.titleLarge, color = TextMain)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(recents.drop(1), key = { it.uri }) { f ->
                        TvCard(onClick = { open(f) }, modifier = Modifier.width(210.dp)) {
                            PdfTile(Modifier.fillMaxWidth().height(120.dp))
                            Column(Modifier.padding(12.dp)) {
                                Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text("${f.pageCount} pages", style = MaterialTheme.typography.bodyMedium, color = TextDim)
                            }
                        }
                    }
                }
            }
        } else {
            Text("No recent files yet", style = MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(8.dp))
            Text(
                "Open a PDF from internal storage, a USB drive, or the system file picker.",
                style = MaterialTheme.typography.bodyLarge, color = TextDim
            )
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvButton(
                "Browse files", Icons.Default.Folder,
                if (recents.isEmpty()) Modifier.focusRequester(focus) else Modifier
            ) { vm.screen = Screen.Browser(false) }
            TvButton("System file picker", Icons.Default.PictureAsPdf, onClick = onPick)
        }
    }
}
