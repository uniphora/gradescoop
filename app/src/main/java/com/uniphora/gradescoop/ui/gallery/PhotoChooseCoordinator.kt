package com.uniphora.gradescoop.ui.gallery

import com.uniphora.gradescoop.R

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.uniphora.gradescoop.data.local.HeroImageStore
import com.uniphora.gradescoop.data.media.GalleryPermission
import com.uniphora.gradescoop.data.media.ImageBeautyScorer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Entry point for “choose photo”:
 * - Allowed → branded gallery immediately
 * - Not granted (incl. “Ask every time”) → always show promo, then OS permission dialog
 * - Native picker ONLY via Cancel / gallery “More” — never auto-fallback
 */
@Composable
fun rememberPhotoChooseHandler(
    galleryTitle: String = "Choose photo",
    onSavedPath: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onSavedLatest by rememberUpdatedState(onSavedPath)

    var showPromo by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var editFromNative by remember { mutableStateOf<Bitmap?>(null) }

    val nativePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                ImageBeautyScorer.decodeSampled(context, uri, 2048)
            }
            if (bmp != null) editFromNative = bmp
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        GalleryPermission.markAsked(context)
        if (GalleryPermission.isGranted(context)) {
            showGallery = true
        } else {
            // Denied / dismissed / Ask-every-time without allow → show promo again.
            // Do NOT open the system picker.
            showPromo = true
        }
    }

    if (showPromo) {
        AlertDialog(
            onDismissRequest = { showPromo = false },
            title = { Text(stringResource(R.string.label_use_picker_title)) },
            text = {
                Text(
                    "Smart suggestions surface sharper, well-lit, colorful campus-style shots. " +
                        "Browse recent photos with endless scroll, long-press to enlarge, " +
                        "then rotate and fine-tune light, color, and warmth before you save.\n\n" +
                        "GradeScoop needs access to your photos (or storage on older Android). " +
                        "Please choose Allow when prompted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPromo = false
                        if (GalleryPermission.isGranted(context)) {
                            showGallery = true
                        } else {
                            permissionLauncher.launch(GalleryPermission.requiredPermissions())
                        }
                    }
                ) { Text(stringResource(R.string.label_continue)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPromo = false
                        nativePicker.launch("image/*")
                    }
                ) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showGallery) {
        BrandedGalleryFlow(
            title = galleryTitle,
            onDismiss = { showGallery = false },
            onSavedPath = { path ->
                showGallery = false
                onSavedLatest(path)
            },
            skipPermissionBootstrap = true
        )
    }

    editFromNative?.let { bmp ->
        ImageAdjustEditorDialog(
            source = bmp,
            onCancel = { editFromNative = null },
            onDone = { edited ->
                scope.launch {
                    val store = HeroImageStore(context)
                    val path = withContext(Dispatchers.IO) { store.saveBitmap(edited) }
                    editFromNative = null
                    if (path != null) onSavedLatest(path)
                }
            }
        )
    }

    return {
        // Always re-check. Ask every time → not granted → promo (never native).
        if (GalleryPermission.isGranted(context)) {
            showGallery = true
        } else {
            showPromo = true
        }
    }
}
