package com.tvpdf.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpdf.app.AppViewModel
import com.tvpdf.app.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private data class Entry(val file: File?, val label: String, val sub: String, val isDir: Boolean, val isUp: Boolean = false)

private fun hasStorageAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

private fun storageRoots(): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    val internal = Environment.getExternalStorageDirectory()
    if (internal.canRead()) out += "Internal storage" to internal.path
    File("/storage").listFiles()?.forEach { f ->
        if (f.name != "emulated" && f.name != "self" && f.canRead()) out += "USB / SD drive (${f.name})" to f.path
    }
    return out
}

private fun buildEntries(path: String?, q: String, byDate: Boolean, roots: List<Pair<String, String>>): List<Entry> {
    val needle = q.trim()
    if (needle.isNotEmpty()) {
        val starts = if (path != null) listOf(File(path)) else roots.map { File(it.second) }
        return starts.flatMap { s ->
            s.walkTopDown().maxDepth(8)
                .onEnter { !it.name.startsWith(".") && it.name != "Android" }
                .filter { it.isFile && it.extension.equals("pdf", true) && it.name.contains(needle, true) }
                .take(200).toList()
        }.take(300).map { Entry(it, it.name, it.parent ?: "", false) }
    }
    if (path == null) return roots.map { Entry(File(it.second), it.first, it.second, true) }

    val kids = File(path).listFiles()
        ?.filter { !it.name.startsWith(".") && (it.isDirectory || it.extension.equals("pdf", true)) }
        ?: emptyList()
    val base = compareByDescending<File> { it.isDirectory }
    val cmp = if (byDate) base.thenByDescending { it.lastModified() } else base.thenBy { it.name.lowercase() }
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    return listOf(Entry(null, "..", "Up one level", true, true)) + kids.sortedWith(cmp).map {
        Entry(it, it.name, if (it.isDirectory) "Folder" else "${it.length().fmtSize()}  ·  ${df.format(Date(it.lastModified()))}", it.isDirectory)
    }
}

@Composable
fun BrowserScreen(vm: AppViewModel, focusSearch: Boolean, onPick: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasStorageAccess(ctx)) }
    LifecycleResumeEffect(Unit) { granted = hasStorageAccess(ctx); onPauseOrDispose { } }

    var path by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var byDate by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val roots = remember(granted) { storageRoots() }

    val entries by produceState(emptyList<Entry>(), path, query, byDate, granted) {
        value = if (granted) withContext(Dispatchers.IO) { buildEntries(path, query, byDate, roots) } else emptyList()
    }

    val voice = rememberVoiceInput { query = it }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = hasStorageAccess(ctx)
    }

    fun goUp() {
        val p = path ?: return
        val parent = File(p).parent
        path = if (roots.any { it.second == p } || parent == null) null else parent
    }

    fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            } catch (e: Exception) {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (e2: Exception) {
                    Toast.makeText(ctx, "This TV has no file-access settings screen. Use the system file picker instead.", Toast.LENGTH_LONG).show()
                }
            }
        } else permLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    BackHandler {
        if (query.isNotEmpty()) query = ""
        else if (path != null) goUp()
        else vm.screen = Screen.Home
    }
    LaunchedEffect(focusSearch) { if (focusSearch) runCatching { searchFocus.requestFocus() } }

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp)) {
        Text("Browse files", style = MaterialTheme.typography.headlineSmall, color = TextMain)
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                query.isNotBlank() -> "Search results for \"$query\""
                path == null -> "Storage"
                else -> path!!
            },
            style = MaterialTheme.typography.bodyMedium, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TvTextField(query, { query = it }, "Search PDFs by name", Modifier.weight(1f).focusRequester(searchFocus))
            TvButton("Voice", Icons.Default.Mic) { voice() }
            TvButton(if (byDate) "Sort: Date" else "Sort: Name", Icons.Default.Sort) { byDate = !byDate }
            TvButton("System picker", Icons.Default.PictureAsPdf, onClick = onPick)
        }
        Spacer(Modifier.height(16.dp))

        if (!granted) {
            Text("TVPDF needs permission to read files on this TV.", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton("Allow file access", Icons.Default.Folder) { requestAccess() }
                TvButton("Use system picker instead", Icons.Default.PictureAsPdf, onClick = onPick)
            }
        } else if (entries.isEmpty()) {
            Text(
                if (query.isNotBlank()) "No PDFs found." else "No PDFs or folders here.",
                style = MaterialTheme.typography.titleMedium, color = TextDim
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
            ) {
                items(entries, key = { it.file?.path ?: "up" }) { e ->
                    TvCard(
                        onClick = {
                            when {
                                e.isUp -> goUp()
                                e.isDir -> { query = ""; path = e.file!!.path }
                                else -> vm.open(Uri.fromFile(e.file!!), e.label)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (e.isDir) Icons.Default.Folder else Icons.Default.PictureAsPdf, null,
                                Modifier.size(32.dp), tint = if (e.isDir) TextDim else Accent
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(e.sub, style = MaterialTheme.typography.bodyMedium, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
