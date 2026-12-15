package com.uniphora.gradescoop.ui.gallery

import com.uniphora.gradescoop.R

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.uniphora.gradescoop.data.local.HeroImageStore
import com.uniphora.gradescoop.data.media.DeviceGalleryRepository
import com.uniphora.gradescoop.data.media.DeviceImage
import com.uniphora.gradescoop.data.media.GalleryPermission
import com.uniphora.gradescoop.data.media.ImageBeautyScorer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

private data class HoldPreview(
    val uri: Uri,
    val startBounds: Rect
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandedGalleryFlow(
    title: String = "Campus photo",
    onDismiss: () -> Unit,
    onSavedPath: (String) -> Unit,
    skipPermissionBootstrap: Boolean = false
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            // Edge-to-edge so Compose WindowInsets (safeDrawing) are non-zero.
            // With decorFits=true, nav-bar insets often report 0 while OEMs still
            // draw the dialog under the gesture bar — cutting off Reset/Done.
            decorFitsSystemWindows = false
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BrandedGalleryContent(
                title = title,
                onDismiss = onDismiss,
                onSavedPath = onSavedPath,
                skipPermissionBootstrap = skipPermissionBootstrap
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandedGalleryContent(
    title: String,
    onDismiss: () -> Unit,
    onSavedPath: (String) -> Unit,
    skipPermissionBootstrap: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { HeroImageStore(context) }
    val repo = remember { DeviceGalleryRepository(context) }
    val gridState = rememberLazyGridState()

    var permissionGranted by remember { mutableStateOf(GalleryPermission.isGranted(context)) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    var images by remember { mutableStateOf<List<DeviceImage>>(emptyList()) }
    var recommended by remember { mutableStateOf<List<DeviceImage>>(emptyList()) }
    var holdPreview by remember { mutableStateOf<HoldPreview?>(null) }
    var enlargeBmp by remember { mutableStateOf<Bitmap?>(null) }
    var editBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val holdProgress = remember { Animatable(0f) }
    var holdAnimJob by remember { mutableStateOf<Job?>(null) }

    val systemPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) {
            onDismiss()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            selecting = true
            val bmp = withContext(Dispatchers.IO) {
                ImageBeautyScorer.decodeSampled(context, uri, 2048)
            }
            selecting = false
            if (bmp != null) editBitmap = bmp else onDismiss()
        }
    }

    fun openNativeFallback() {
        systemPicker.launch("image/*")
    }

    fun openForEdit(uri: Uri) {
        scope.launch {
            selecting = true
            val bmp = withContext(Dispatchers.IO) {
                ImageBeautyScorer.decodeSampled(context, uri, 2048)
            }
            selecting = false
            if (bmp != null) editBitmap = bmp
        }
    }

    fun startHoldPreview(uri: Uri, bounds: Rect) {
        holdAnimJob?.cancel()
        holdAnimJob = scope.launch {
            holdPreview = HoldPreview(uri, bounds)
            holdProgress.snapTo(0f)
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    fun endHoldPreview(uri: Uri) {
        if (holdPreview?.uri != uri && holdPreview != null) return
        holdAnimJob?.cancel()
        holdAnimJob = scope.launch {
            holdProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMedium
                )
            )
            if (holdPreview?.uri == uri) {
                holdPreview = null
                enlargeBmp = null
            }
        }
    }

    suspend fun loadNextPage(): Boolean {
        if (loading || loadingMore || endReached) return false
        val current = images
        if (current.isEmpty()) return false
        // Oldest already loaded (newest-first list → last / min date)
        val anchor = current.minWithOrNull(
            compareBy<DeviceImage> { it.dateAddedSec }.thenBy { it.id }
        ) ?: return false
        loadingMore = true
        return try {
            val next = repo.loadPage(
                beforeDateAddedSec = anchor.dateAddedSec,
                beforeId = anchor.id,
                limit = DeviceGalleryRepository.PAGE_SIZE
            )
            if (next.isEmpty()) {
                endReached = true
                false
            } else {
                val existing = current.map { it.id }.toHashSet()
                val appended = next.filter { it.id !in existing }
                if (appended.isEmpty()) {
                    endReached = true
                    false
                } else {
                    images = (current + appended).sortedWith(
                        compareByDescending<DeviceImage> { it.dateAddedSec }
                            .thenByDescending { it.id }
                    )
                    if (next.size < DeviceGalleryRepository.PAGE_SIZE) endReached = true
                    true
                }
            }
        } catch (_: Exception) {
            endReached = true
            false
        } finally {
            loadingMore = false
        }
    }

    suspend fun fillViewport() {
        var guard = 0
        while (currentCoroutineContext().isActive && guard++ < 20 && !endReached) {
            yield()
            if (gridState.canScrollForward) break
            if (!loadNextPage()) break
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        GalleryPermission.markAsked(context)
        permissionGranted = GalleryPermission.isGranted(context)
        // Deny / Ask-every-time without Allow → stay on in-app prompt. Never native fallback.
    }

    LaunchedEffect(skipPermissionBootstrap) {
        if (skipPermissionBootstrap) {
            permissionGranted = GalleryPermission.isGranted(context)
            if (!permissionGranted) {
                permissionLauncher.launch(GalleryPermission.requiredPermissions())
            }
            return@LaunchedEffect
        }
        if (!GalleryPermission.isGranted(context)) {
            permissionLauncher.launch(GalleryPermission.requiredPermissions())
        } else {
            permissionGranted = true
        }
    }

    LaunchedEffect(permissionGranted) {
        if (!permissionGranted) return@LaunchedEffect
        loading = true
        endReached = false
        try {
            val loaded = repo.loadPage(null, null, DeviceGalleryRepository.PAGE_SIZE)
            val picks = ImageBeautyScorer.recommend(context, loaded, count = 6)
            images = loaded
            recommended = picks
            endReached = loaded.size < DeviceGalleryRepository.PAGE_SIZE
        } catch (_: Exception) {
            images = emptyList()
            recommended = emptyList()
            endReached = true
        } finally {
            loading = false
        }
        gridState.scrollToItem(0)
        fillViewport()
    }

    LaunchedEffect(gridState, permissionGranted) {
        if (!permissionGranted) return@LaunchedEffect
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = info.totalItemsCount
            val canForward = gridState.canScrollForward
            // Track size so each append can re-trigger while parked at the bottom.
            listOf(last, total, if (canForward) 1 else 0, images.size)
        }
            .distinctUntilChanged()
            .collect { values ->
                val last = values[0]
                val total = values[1]
                val canForward = values[2] == 1
                if (loading || endReached || loadingMore) return@collect
                if (total <= 0) return@collect
                val nearEnd = last >= 0 && last >= total - 10
                val shortContent = !canForward
                if (nearEnd || shortContent) {
                    if (shortContent) fillViewport() else loadNextPage()
                }
            }
    }

    LaunchedEffect(holdPreview?.uri) {
        val uri = holdPreview?.uri ?: run {
            return@LaunchedEffect
        }
        enlargeBmp = withContext(Dispatchers.IO) {
            ImageBeautyScorer.decodeSampled(context, uri, 2048)
        }
    }

    editBitmap?.let { bmp ->
        // Stay in this dialog. A second Dialog on top gets zero nav-bar insets
        // (targetSdk 35) and the Done button draws under the gesture bar.
        ImageAdjustEditor(
            source = bmp,
            onCancel = { editBitmap = null },
            onDone = { edited ->
                scope.launch {
                    selecting = true
                    val path = withContext(Dispatchers.IO) { store.saveBitmap(edited) }
                    selecting = false
                    editBitmap = null
                    if (path != null) onSavedPath(path) else onDismiss()
                }
            }
        )
        return
    }

    val recommendedIds = remember(recommended) { recommended.map { it.id }.toHashSet() }
    // Newest DATE_ADDED first; keep suggested out of Recent to avoid duplicates.
    val recentNewestFirst = remember(images, recommendedIds) {
        images
            .filter { it.id !in recommendedIds }
            .sortedWith(
                compareByDescending<DeviceImage> { it.dateAddedSec }
                    .thenByDescending { it.id }
            )
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, fontWeight = FontWeight.Bold)
                            Text(
                                "GradeScoop",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = { openNativeFallback() }) { Text(stringResource(R.string.label_more)) }
                    }
                )
            }
        ) { padding ->
            when {
                !permissionGranted -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Photo access needed",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "GradeScoop needs access to your photos so the gallery can show " +
                                "smart campus picks and recent shots. Choose Allow when asked.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            permissionLauncher.launch(GalleryPermission.requiredPermissions())
                        }) { Text(stringResource(R.string.label_allow_photo)) }
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                    }
                }
                loading -> {
                    Box(
                        Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                }
                else -> {
                    val recentFirstGridIndex = remember(recommended.size) {
                        var i = 0
                        if (recommended.isNotEmpty()) {
                            i += 1 // suggested header
                            i += (recommended.size + 1) / 2 // 2-up rows
                        }
                        i += 1 // recent header
                        i
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            state = gridState,
                            contentPadding = PaddingValues(start = 12.dp, end = 28.dp, top = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (recommended.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "suggested_header") {
                                    Text(
                                        "Suggested for you",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                    )
                                }
                                items(
                                    items = recommended.chunked(2),
                                    key = { row -> "rec_row_${row.first().id}" },
                                    span = { GridItemSpan(maxLineSpan) }
                                ) { row ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        row.forEach { img ->
                                            GalleryThumb(
                                                uri = img.uri,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1.35f),
                                                dimmed = holdPreview?.uri == img.uri,
                                                onClick = { openForEdit(img.uri) },
                                                onHoldStart = { startHoldPreview(img.uri, it) },
                                                onHoldEnd = { endHoldPreview(img.uri) }
                                            )
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }

                            item(span = { GridItemSpan(maxLineSpan) }, key = "recent_header") {
                                Text(
                                    "Recent",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                )
                            }

                            items(recentNewestFirst, key = { it.id }) { img ->
                                GalleryThumb(
                                    uri = img.uri,
                                    modifier = Modifier.aspectRatio(1f),
                                    dimmed = holdPreview?.uri == img.uri,
                                    onClick = { openForEdit(img.uri) },
                                    onHoldStart = { startHoldPreview(img.uri, it) },
                                    onHoldEnd = { endHoldPreview(img.uri) }
                                )
                            }

                            if (loadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "loading_more") {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator(Modifier.size(28.dp)) }
                                }
                            }
                        }

                        GalleryFastScroller(
                            gridState = gridState,
                            recentImages = recentNewestFirst,
                            recentFirstGridIndex = recentFirstGridIndex,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }

        // Non-focusable so finger-up still reaches the thumb underneath.
        holdPreview?.let { preview ->
            val config = LocalConfiguration.current
            Popup(
                onDismissRequest = {},
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    excludeFromSystemGesture = true
                )
            ) {
                Box(
                    Modifier.size(config.screenWidthDp.dp, config.screenHeightDp.dp)
                ) {
                    HoldPreviewOverlay(
                        startBounds = preview.startBounds,
                        progress = holdProgress.value,
                        bitmap = enlargeBmp
                    )
                }
            }
        }

        if (selecting) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun HoldPreviewOverlay(
    startBounds: Rect,
    progress: Float,
    bitmap: Bitmap?
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val screenH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val t = progress.coerceIn(0f, 1f)
        // Smoothstep for ease-in-out pop
        val eased = t * t * (3f - 2f * t)

        val bmp = bitmap
        val target = if (bmp != null && bmp.width > 0 && bmp.height > 0) {
            fitRect(Size(screenW, screenH), bmp.width.toFloat() / bmp.height)
        } else {
            Rect(48f, 48f, screenW - 48f, screenH - 48f)
        }

        val left = lerp(startBounds.left, target.left, eased)
        val top = lerp(startBounds.top, target.top, eased)
        val right = lerp(startBounds.right, target.right, eased)
        val bottom = lerp(startBounds.bottom, target.bottom, eased)
        val width = (right - left).coerceAtLeast(1f)
        val height = (bottom - top).coerceAtLeast(1f)
        val density = LocalDensity.current

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = eased * 0.88f }
                .background(Color.Black)
        )

        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .graphicsLayer {
                        translationX = left
                        translationY = top
                        // Subtle scale overshoot feel near the end of the pop-in
                        val punch = 1f + 0.03f * kotlin.math.sin((eased * Math.PI).toFloat())
                        scaleX = punch
                        scaleY = punch
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    }
                    .size(
                        width = with(density) { width.toDp() },
                        height = with(density) { height.toDp() }
                    )
                    .clip(RoundedCornerShape(((1f - eased) * 14f).dp))
            )
        } else {
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = left
                        translationY = top
                    }
                    .size(
                        width = with(density) { width.toDp() },
                        height = with(density) { height.toDp() }
                    )
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun fitRect(container: Size, aspect: Float): Rect {
    val pad = 28f
    val availW = (container.width - pad * 2).coerceAtLeast(1f)
    val availH = (container.height - pad * 2).coerceAtLeast(1f)
    val containerAspect = availW / availH
    val (w, h) = if (aspect > containerAspect) {
        availW to (availW / aspect)
    } else {
        (availH * aspect) to availH
    }
    val left = (container.width - w) / 2f
    val top = (container.height - h) / 2f
    return Rect(left, top, left + w, top + h)
}

@Composable
private fun GalleryThumb(
    uri: Uri,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    onClick: () -> Unit,
    onHoldStart: (Rect) -> Unit,
    onHoldEnd: () -> Unit
) {
    val context = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val onClickLatest by rememberUpdatedState(onClick)
    val onHoldStartLatest by rememberUpdatedState(onHoldStart)
    val onHoldEndLatest by rememberUpdatedState(onHoldEnd)

    LaunchedEffect(uri) {
        bmp = withContext(Dispatchers.IO) {
            ImageBeautyScorer.decodeSampled(context, uri, 256)
        }
    }
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (dimmed) 0.28f else 1f }
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(uri) {
                detectTapGestures(
                    onTap = { onClickLatest() },
                    onLongPress = { onHoldStartLatest(bounds) },
                    onPress = {
                        tryAwaitRelease()
                        onHoldEndLatest()
                    }
                )
            }
    ) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
