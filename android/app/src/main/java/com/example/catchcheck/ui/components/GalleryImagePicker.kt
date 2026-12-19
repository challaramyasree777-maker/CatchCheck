package com.example.catchcheck.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Reusable gallery image picker, built on the Android Photo Picker
 * (falls back automatically to a system picker on older devices).
 *
 * Requires no storage permissions. The returned [Uri] is transient — decode it
 * immediately after delivery; it grants read access for the calling session only.
 *
 * Usage:
 * ```
 * val pickImage = rememberGalleryImagePicker { uri ->
 *     uri ?: return@rememberGalleryImagePicker // user cancelled
 *     // decode the image right away
 * }
 * Button(onClick = pickImage) { Text("Pick from Gallery") }
 * ```
 */
@Composable
fun rememberGalleryImagePicker(onImagePicked: (Uri?) -> Unit): () -> Unit {
    // Keep the latest lambda so the remembered launcher never captures a stale callback.
    val currentOnImagePicked by rememberUpdatedState(onImagePicked)

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> currentOnImagePicked(uri) }

    return {
        launcher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }
}
