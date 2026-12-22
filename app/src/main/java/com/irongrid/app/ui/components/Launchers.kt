package com.irongrid.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher

const val NO_FILE_APP = "Auf diesem Gerät ist keine App für Dateien verfügbar."
const val NO_CAMERA_APP = "Auf diesem Gerät ist keine Kamera-App verfügbar."

/** Opens another app, or shows [missing] if the device has none for the job. */
fun <I> ActivityResultLauncher<I>.launchOrExplain(context: Context, input: I, missing: String) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, missing, Toast.LENGTH_LONG).show()
    }
}
