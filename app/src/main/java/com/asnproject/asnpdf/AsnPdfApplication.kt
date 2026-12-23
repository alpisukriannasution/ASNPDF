package com.asnproject.asnpdf

import android.app.Application
import com.asnproject.asnpdf.util.CacheManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AsnPdfApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            CacheManager.clearStale(applicationContext)
        }
    }
}
