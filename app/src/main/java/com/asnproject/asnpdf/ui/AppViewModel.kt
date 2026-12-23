package com.asnproject.asnpdf.ui

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class AppViewModel : ViewModel() {

    var incoming by mutableStateOf<Uri?>(null)

    private var pending: Uri? = null

    fun handOff(uri: Uri) {
        pending = uri
    }

    fun takePending(): Uri? = pending.also { pending = null }
}
