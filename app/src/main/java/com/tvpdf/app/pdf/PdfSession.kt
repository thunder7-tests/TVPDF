package com.tvpdf.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * One open PDF. PdfRenderer allows a single open page at a time, so every
 * access goes through a mutex. Rendered bitmaps are kept in a byte-limited LRU cache.
 */
class PdfSession private constructor(
    val file: File,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) {
    val pageCount: Int = renderer.pageCount
    private val lock = Mutex()
    private val sizes = HashMap<Int, Pair<Float, Float>>()

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 5).toInt().coerceAtMost(200 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Page size in PDF points (1/72 inch). */
    suspend fun pageSize(index: Int): Pair<Float, Float> = withContext(Dispatchers.IO) {
        lock.withLock {
            sizes.getOrPut(index) {
                val p = renderer.openPage(index)
                try { p.width.toFloat() to p.height.toFloat() } finally { p.close() }
            }
        }
    }

    /** Renders page [index] at [width] pixels wide (height follows the aspect ratio). */
    suspend fun render(index: Int, width: Int): Bitmap = withContext(Dispatchers.IO) {
        val key = "$index@$width"
        cache.get(key)?.let { return@withContext it }
        lock.withLock {
            cache.get(key)?.let { return@withLock it }
            val page = renderer.openPage(index)
            try {
                val h = (width * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            } finally {
                page.close()
            }
        }
    }

    fun close() {
        runCatching { cache.evictAll() }
        runCatching { renderer.close() }
        runCatching { pfd.close() }
        runCatching { file.delete() }
    }

    companion object {
        /** Copies the document into the app cache (content:// URIs aren't seekable) and opens it. */
        suspend fun open(ctx: Context, uri: Uri): PdfSession = withContext(Dispatchers.IO) {
            val dest = File(ctx.cacheDir, "open_${System.nanoTime()}.pdf")
            val input = ctx.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Can't read file")
            input.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
            val pfd = ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                PdfSession(dest, pfd, PdfRenderer(pfd))
            } catch (e: Exception) {
                runCatching { pfd.close() }
                dest.delete()
                throw e
            }
        }
    }
}
