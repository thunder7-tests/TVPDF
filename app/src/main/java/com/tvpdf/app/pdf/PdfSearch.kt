package com.tvpdf.app.pdf

import android.graphics.RectF
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File

/** One match. [rects] are in PDF points, origin top-left of the page (may be empty if unknown). */
data class Hit(val page: Int, val rects: List<RectF>)

object PdfSearch {
    private const val MAX_HITS = 500

    fun find(file: File, query: String): List<Hit> {
        val doc = PDDocument.load(file)
        try {
            val finder = Finder(query)
            finder.getText(doc)
            return finder.hits
        } finally {
            doc.close()
        }
    }

    private class Finder(private val q: String) : PDFTextStripper() {
        val hits = mutableListOf<Hit>()

        override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
            var idx = text.indexOf(q, 0, ignoreCase = true)
            while (idx >= 0 && hits.size < MAX_HITS) {
                val rects = if (textPositions.size == text.length) {
                    val s = textPositions.subList(idx, idx + q.length)
                    listOf(
                        RectF(
                            s.minOf { it.xDirAdj },
                            s.minOf { it.yDirAdj - it.heightDir },
                            s.maxOf { it.xDirAdj + it.widthDirAdj },
                            s.maxOf { it.yDirAdj }
                        )
                    )
                } else emptyList()
                hits += Hit(currentPageNo - 1, rects)
                idx = text.indexOf(q, idx + q.length, ignoreCase = true)
            }
        }
    }
}
