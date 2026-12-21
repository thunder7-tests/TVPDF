package com.tvpdf.app

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class TvPdfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
