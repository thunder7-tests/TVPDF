package com.tvpdf.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpdf.app.AppViewModel
import com.tvpdf.app.pdf.Hit
import com.tvpdf.app.pdf.PdfSearch
import com.tvpdf.app.pdf.PdfSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class Panel { None, Overlay, Grid, Search, Jump }

private val ZOOM_LEVELS = listOf(1f, 1.5f, 2f, 3f)
private const val MAX_RENDER_WIDTH = 3000f

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ViewerScreen(vm: AppViewModel) {
    val session = vm.session ?: return
    val settings = vm.settings
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val last = session.pageCount - 1

    var page by remember { mutableIntStateOf(vm.startPage) }
    var zoomIdx by remember { mutableIntStateOf(0) }
    var fitPage by remember { mutableStateOf(settings.fitPage) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var gotoBottom by remember { mutableStateOf(false) }
    var focusTop by remember { mutableStateOf<Float?>(null) }   // PDF-point Y to bring into view
    var panel by remember { mutableStateOf(Panel.None) }
    var tick by remember { mutableIntStateOf(0) }
    var showBadge by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Hit>>(emptyList()) }
    var hitIdx by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }

    val rootFocus = remember { FocusRequester() }
    val alpha = remember { Animatable(1f) }
    val pageNow by rememberUpdatedState(page)

    DisposableEffect(settings.keepAwake) {
        view.keepScreenOn = settings.keepAwake
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) { onDispose { vm.saveProgress(pageNow) } }

    LaunchedEffect(page) {
        showBadge = true
        if (settings.fade) { alpha.snapTo(0.25f); alpha.animateTo(1f, tween(160)) }
        delay(900); vm.saveProgress(page)
        delay(700); showBadge = false
    }
    LaunchedEffect(panel) { if (panel == Panel.None) runCatching { rootFocus.requestFocus() } }
    LaunchedEffect(panel, tick) { if (panel == Panel.Overlay) { delay(4500); panel = Panel.None } }
    BackHandler { if (panel != Panel.None) panel = Panel.None else vm.closeViewer() }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF050506))) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()

        val sizeState by produceState(Triple(-1, 612f, 792f), page, session) {
            val (w, h) = session.pageSize(page)
            value = Triple(page, w, h)
        }
        val ready = sizeState.first == page
        val ptW = sizeState.second
        val ptH = sizeState.third
        val aspect = ptH / ptW
        val zoom = ZOOM_LEVELS[zoomIdx]
        val baseW = if (fitPage) min(viewW, viewH / aspect) else viewW
        val pageW = baseW * zoom
        val pageH = pageW * aspect
        val maxX = max(0f, (pageW - viewW) / 2f)
        val maxY = max(0f, pageH - viewH)
        val scale = pageW / ptW

        val renderW = ((min(pageW, MAX_RENDER_WIDTH) / 16f).roundToInt() * 16).coerceAtLeast(16)
        val img by produceState<ImageBitmap?>(null, page, renderW) {
            value = session.render(page, renderW).asImageBitmap()
        }
        LaunchedEffect(page, renderW) {
            delay(150)
            runCatching {
                if (page < last) session.render(page + 1, renderW)
                if (page > 0) session.render(page - 1, renderW)
            }
        }

        // Keep pan inside bounds; apply "go to bottom" / "bring match into view" once the page size is known.
        LaunchedEffect(ready, maxX, maxY, focusTop, gotoBottom) {
            if (!ready) return@LaunchedEffect
            val ft = focusTop
            if (gotoBottom) { panY = maxY; gotoBottom = false }
            else if (ft != null) { panY = (ft * scale - viewH / 3f).coerceIn(0f, maxY); focusTop = null }
            panX = panX.coerceIn(-maxX, maxX)
            panY = panY.coerceIn(0f, maxY)
        }

        fun goPage(target: Int, bottom: Boolean) {
            val t = target.coerceIn(0, last)
            if (t == page) return
            page = t; panX = 0f; panY = 0f; gotoBottom = bottom
        }

        fun showHit(i: Int) {
            if (hits.isEmpty()) return
            hitIdx = ((i % hits.size) + hits.size) % hits.size
            val h = hits[hitIdx]
            if (h.page != page) { page = h.page; panX = 0f; panY = 0f; gotoBottom = false }
            focusTop = h.rects.firstOrNull()?.top ?: 0f
            status = "${hitIdx + 1} of ${hits.size}"
        }

        fun runSearch() {
            val q = query.trim()
            if (q.isEmpty() || searching) return
            searching = true; status = "Searching…"
            scope.launch {
                val r = withContext(Dispatchers.Default) { runCatching { PdfSearch.find(session.file, q) } }
                searching = false
                r.onSuccess {
                    hits = it
                    if (it.isEmpty()) { hitIdx = -1; status = "No matches" } else showHit(0)
                }.onFailure { status = "Search failed" }
            }
        }

        fun turn(dir: Int, repeat: Int) {
            val n = when { repeat == 0 -> 1; repeat >= 6 && repeat % 3 == 0 -> 5; else -> 0 }
            if (n > 0) goPage(page + dir * n, false)
        }

        fun handleKey(e: KeyEvent): Boolean {
            if (panel != Panel.None) return false
            val k = e.key
            // Open the overlay on key *up* so the release can't click a button that just took focus.
            if (k == Key.DirectionCenter || k == Key.Enter || k == Key.NumPadEnter || k == Key.Menu) {
                if (e.type == KeyEventType.KeyUp) { tick++; panel = Panel.Overlay }
                return true
            }
            val handled = k == Key.DirectionLeft || k == Key.DirectionRight || k == Key.DirectionUp ||
                k == Key.DirectionDown || k == Key.MediaPlayPause || k == Key.MediaPlay ||
                k == Key.MediaPause || k == Key.PageUp || k == Key.PageDown
            if (!handled) return false
            if (e.type != KeyEventType.KeyDown) return true
            val rc = e.nativeKeyEvent.repeatCount
            val stepX = viewW * 0.2f
            val stepY = viewH * 0.25f
            when (k) {
                Key.DirectionLeft ->
                    if (maxX > 1f && panX > -maxX + 1f) panX = (panX - stepX).coerceAtLeast(-maxX) else turn(-1, rc)
                Key.DirectionRight ->
                    if (maxX > 1f && panX < maxX - 1f) panX = (panX + stepX).coerceAtMost(maxX) else turn(1, rc)
                Key.DirectionDown ->
                    if (panY < maxY - 1f) panY = (panY + stepY).coerceAtMost(maxY)
                    else if (page < last) goPage(page + 1, false)
                Key.DirectionUp ->
                    if (panY > 1f) panY = (panY - stepY).coerceAtLeast(0f)
                    else if (page > 0) goPage(page - 1, true)
                Key.PageDown -> goPage(page + 1, false)
                Key.PageUp -> goPage(page - 1, false)
                else -> fitPage = !fitPage   // Play/Pause toggles fit width / fit page
            }
            return true
        }

        val pageHits = remember(hits, page) { hits.withIndex().filter { it.value.page == page } }

        Box(
            Modifier.fillMaxSize()
                .focusRequester(rootFocus)
                .focusable()
                .onPreviewKeyEvent { handleKey(it) }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val bmp = img ?: return@Canvas
                val left = (viewW - pageW) / 2f - panX
                val top = if (pageH <= viewH) (viewH - pageH) / 2f else -panY
                drawImage(
                    bmp,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(pageW.roundToInt(), pageH.roundToInt()),
                    alpha = alpha.value,
                    filterQuality = FilterQuality.Medium
                )
                pageHits.forEach { (i, h) ->
                    val color = if (i == hitIdx) Accent.copy(alpha = 0.55f) else Color(0xFFFFD54F).copy(alpha = 0.4f)
                    h.rects.forEach { r ->
                        drawRect(
                            color,
                            topLeft = Offset(left + r.left * scale, top + r.top * scale),
                            size = Size(r.width() * scale, r.height() * scale)
                        )
                    }
                }
            }
        }

        // Small page badge after turning pages
        if (showBadge && panel == Panel.None) {
            Text(
                "${page + 1} / ${session.pageCount}",
                style = MaterialTheme.typography.titleMedium, color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 48.dp, vertical = 27.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        AnimatedVisibility(panel == Panel.Overlay, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
            OverlayBars(
                name = vm.fileName, page = page, total = session.pageCount,
                zoomPct = (zoom * 100).roundToInt(), fitPage = fitPage, hasHits = hits.isNotEmpty(),
                onTick = { tick++ },
                onSearch = { panel = Panel.Search },
                onJump = { panel = Panel.Jump },
                onZoom = { zoomIdx = (zoomIdx + 1) % ZOOM_LEVELS.size; panX = 0f },
                onFit = { fitPage = !fitPage },
                onGrid = { panel = Panel.Grid }
            )
        }
        if (panel == Panel.Search) {
            SearchBar(
                query = query, onQuery = { query = it }, status = status, searching = searching,
                hasHits = hits.isNotEmpty(),
                onFind = { runSearch() }, onPrev = { showHit(hitIdx - 1) }, onNext = { showHit(hitIdx + 1) },
                onClose = { panel = Panel.None },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (panel == Panel.Jump) {
            JumpBar(
                current = page, total = session.pageCount,
                onGo = { goPage(it, false); panel = Panel.None },
                onClose = { panel = Panel.None },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (panel == Panel.Grid) {
            PageGrid(session, page) { goPage(it, false); panel = Panel.None }
        }
    }
}

@Composable
private fun OverlayBars(
    name: String, page: Int, total: Int, zoomPct: Int, fitPage: Boolean, hasHits: Boolean,
    onTick: () -> Unit, onSearch: () -> Unit, onJump: () -> Unit, onZoom: () -> Unit,
    onFit: () -> Unit, onGrid: () -> Unit
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize().onPreviewKeyEvent { onTick(); false }) {
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent)))
                .padding(horizontal = 48.dp, vertical = 27.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text("Page ${page + 1} of $total", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF2000000))))
                .padding(horizontal = 48.dp, vertical = 27.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
        ) {
            TvButton("Search", Icons.Default.Search, Modifier.focusRequester(first), selected = hasHits, onClick = onSearch)
            TvButton("Go to page", Icons.Default.Description, onClick = onJump)
            TvButton("Zoom $zoomPct%", Icons.Default.ZoomIn, onClick = onZoom)
            TvButton(if (fitPage) "Fit page" else "Fit width", Icons.Default.FitScreen, onClick = onFit)
            TvButton("All pages", Icons.Default.GridView, onClick = onGrid)
        }
    }
}

@Composable
private fun SearchBar(
    query: String, onQuery: (String) -> Unit, status: String, searching: Boolean, hasHits: Boolean,
    onFind: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onClose: () -> Unit, modifier: Modifier
) {
    val field = remember { FocusRequester() }
    val voice = rememberVoiceInput { onQuery(it); onFind() }
    LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF2000000))))
            .padding(horizontal = 48.dp, vertical = 27.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TvTextField(query, onQuery, "Search in document", Modifier.weight(1f).focusRequester(field), onDone = onFind)
            TvButton("Voice", Icons.Default.Mic) { voice() }
            TvButton(if (searching) "…" else "Find", Icons.Default.Search, onClick = onFind)
            if (hasHits) {
                TvButton("Prev", Icons.Default.KeyboardArrowUp, onClick = onPrev)
                TvButton("Next", Icons.Default.KeyboardArrowDown, onClick = onNext)
            }
            TvButton("Close", Icons.Default.Close, onClick = onClose)
        }
        if (status.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(status, style = MaterialTheme.typography.titleMedium, color = Accent)
        }
    }
}

@Composable
private fun JumpBar(current: Int, total: Int, onGo: (Int) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    var text by remember { mutableStateOf("${current + 1}") }
    val go = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { go.requestFocus() } }
    fun target() = (text.toIntOrNull() ?: (current + 1)).coerceIn(1, total)
    fun bump(d: Int) { text = (target() + d).coerceIn(1, total).toString() }

    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF2000000))))
            .padding(horizontal = 48.dp, vertical = 27.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TvButton("−10") { bump(-10) }
            TvButton("−1") { bump(-1) }
            TvTextField(text, { text = it.filter(Char::isDigit).take(6) }, "Page", Modifier.width(140.dp),
                keyboardType = KeyboardType.Number, onDone = { onGo(target() - 1) })
            TvButton("+1") { bump(1) }
            TvButton("+10") { bump(10) }
            TvButton("Go", Icons.Default.Check, Modifier.focusRequester(go)) { onGo(target() - 1) }
            TvButton("First") { onGo(0) }
            TvButton("Last") { onGo(total - 1) }
            TvButton("Close", Icons.Default.Close, onClick = onClose)
        }
        Spacer(Modifier.height(8.dp))
        Text("Page 1 – $total", style = MaterialTheme.typography.bodyMedium, color = TextDim)
    }
}

@Composable
private fun PageGrid(session: PdfSession, current: Int, onPick: (Int) -> Unit) {
    val state = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        state.scrollToItem((current - 6).coerceAtLeast(0))
        delay(120)
        runCatching { focus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xF2101114))
            .padding(horizontal = 48.dp, vertical = 27.dp)
    ) {
        Text("All pages", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6), state = state,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(8.dp)
        ) {
            items(session.pageCount) { i ->
                val bmp by produceState<ImageBitmap?>(null, i) { value = session.render(i, 240).asImageBitmap() }
                TvCard(
                    onClick = { onPick(i) },
                    modifier = if (i == current) Modifier.focusRequester(focus) else Modifier
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.72f).background(Color.White)) {
                        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    }
                    Text(
                        "${i + 1}", style = MaterialTheme.typography.bodyMedium,
                        color = if (i == current) Accent else TextMain,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp)
                    )
                }
            }
        }
    }
}
