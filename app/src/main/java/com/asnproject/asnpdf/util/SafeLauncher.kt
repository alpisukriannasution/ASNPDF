package com.asnproject.asnpdf.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import com.asnproject.asnpdf.R

fun <I> ActivityResultLauncher<I>.launchSafely(input: I, context: Context) {
    try {
        launch(input)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.error_no_file_picker, Toast.LENGTH_LONG).show()
    }
}
