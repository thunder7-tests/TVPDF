package com.tvpdf.app

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.tvpdf.app.data.AppDb
import com.tvpdf.app.data.RecentFile
import com.tvpdf.app.data.SettingsStore
import com.tvpdf.app.pdf.PdfSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Browser(val focusSearch: Boolean) : Screen
    data object Viewer : Screen
    data object Settings : Screen
}

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = Room.databaseBuilder(app, AppDb::class.java, "tvpdf.db").build().dao()

    val settings = SettingsStore(app)
    val recents = dao.recents().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var screen by mutableStateOf<Screen>(Screen.Home)
    var session by mutableStateOf<PdfSession?>(null); private set
    var fileName by mutableStateOf(""); private set
    var startPage by mutableIntStateOf(0); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)

    private var currentUri: String? = null

    fun open(uri: Uri, nameHint: String? = null) {
        if (loading) return
        viewModelScope.launch {
            loading = true
            error = null
            try {
                session?.close(); session = null
                val s = PdfSession.open(app, uri)
                val (name, size) = describe(uri, nameHint)
                val key = uri.toString()
                val prev = dao.get(key)
                startPage = (prev?.lastPage ?: 0).coerceIn(0, (s.pageCount - 1).coerceAtLeast(0))
                dao.upsert(RecentFile(key, name, startPage, s.pageCount, size, System.currentTimeMillis()))
                currentUri = key
                fileName = name
                session = s
                screen = Screen.Viewer
            } catch (e: SecurityException) {
                error = "This PDF is password-protected. Password-protected files aren't supported yet."
            } catch (e: Exception) {
                error = "Couldn't open this file. It may have been moved, or it isn't a valid PDF."
            } finally {
                loading = false
            }
        }
    }

    fun closeViewer() {
        session?.close(); session = null
        currentUri = null
        screen = Screen.Home
    }

    fun saveProgress(page: Int) {
        val u = currentUri ?: return
        viewModelScope.launch { dao.setPage(u, page, System.currentTimeMillis()) }
    }

    fun clearRecents() { viewModelScope.launch { dao.clear() } }

    fun clearCache() {
        app.cacheDir.listFiles()?.forEach { if (it.absolutePath != session?.file?.absolutePath) it.delete() }
    }

    private fun describe(uri: Uri, hint: String?): Pair<String, Long> {
        if (uri.scheme == "file") {
            val f = File(uri.path ?: "")
            return f.name to f.length()
        }
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) {
                val n = it.getString(0)
                val s = if (it.isNull(1)) 0L else it.getLong(1)
                return (n ?: hint ?: "document.pdf") to s
            }
        }
        return (hint ?: uri.lastPathSegment ?: "document.pdf") to 0L
    }

    override fun onCleared() {
        session?.close()
        super.onCleared()
    }
}
