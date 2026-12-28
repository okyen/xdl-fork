package com.junkfood.seal.ui.page.videolist

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.page.player.SEEK_INCREMENT_MS
import com.junkfood.seal.ui.page.player.hasUndecodableVideoTrack
import com.junkfood.seal.ui.page.player.openExternally
import com.junkfood.seal.ui.page.player.playableUriFor
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen swipe viewer for every file that came from one link: pictures render with Coil,
 * videos play through an inlined ExoPlayer that only exists while its page is the settled one, so
 * paging away releases the decoder instead of stacking players.
 */
@Composable
fun MediaGalleryPage(ids: List<Int>, onNavigateBack: () -> Unit) {
    var items by remember { mutableStateOf<List<DownloadedVideoInfo>>(emptyList()) }

    LaunchedEffect(ids) {
        val order = ids.withIndex().associate { (index, id) -> id to index }
        items = DatabaseUtil.getHistoryByIds(ids).sortedBy { order[it.id] ?: Int.MAX_VALUE }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (items.isNotEmpty()) {
            val pagerState = rememberPagerState(pageCount = { items.size })
            var zooming by remember { mutableStateOf(false) }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !zooming,
            ) { page ->
                val item = items[page]
                if (item.isPicture()) {
                    ZoomableGalleryImage(
                        modifier = Modifier.fillMaxSize(),
                        model = galleryImageModel(item.videoPath),
                        contentDescription = item.displayTitle,
                        onZooming = { zooming = it },
                    )
                } else {
                    GalleryVideoPage(path = item.videoPath, active = pagerState.currentPage == page)
                }
            }
            if (items.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${items.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier.align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 14.dp, end = 16.dp),
                )
            }
        } else {
            Text(
                text = stringResource(R.string.file_unavailable),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.close),
                tint = Color.White,
            )
        }
    }
}

/** Coil resolves both an app-internal file path and a persisted SAF document URI. */
private fun galleryImageModel(path: String): Any =
    if (path.startsWith("content://")) Uri.parse(path) else File(path)

private const val MAX_ZOOM = 5f

/**
 * Pinch-zoom / pan / double-tap wrapper for one gallery page. Zooming above 1x suspends the parent
 * HorizontalPager (via [onZooming]) so single-finger pans move the image instead of turning pages;
 * pans are clamped so the image cannot be flung out of view.
 */
@Composable
private fun ZoomableGalleryImage(
    model: Any,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onZooming: (Boolean) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    DisposableEffect(Unit) { onDispose { onZooming(false) } }

    fun clamp(newScale: Float, newOffset: Offset): Offset {
        val width = containerSize.width.toFloat()
        val height = containerSize.height.toFloat()
        if (width <= 0f || height <= 0f) return Offset.Zero
        val maxX = max(0f, width * (newScale - 1f) / 2f)
        val maxY = max(0f, height * (newScale - 1f) / 2f)
        return Offset(newOffset.x.coerceIn(-maxX, maxX), newOffset.y.coerceIn(-maxY, maxY))
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
        onZooming(false)
    }

    AsyncImageImpl(
        modifier =
            modifier
                .onSizeChanged { containerSize = it }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.01f) {
                                reset()
                            } else {
                                scale = 2.5f
                                offset = Offset.Zero
                                onZooming(true)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var active = scale > 1.01f
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val multiTouch = event.changes.size >= 2
                            if (multiTouch) {
                                active = true
                            }
                            if (active) {
                                val nextScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                                val factor = nextScale / scale
                                if (factor != 1f) {
                                    // Zoom around the finger centroid while keeping the image
                                    // glued to it: offset' = k*offset + (1-k)*(centroid-center)
                                    // plus the centroid movement itself.
                                    val centroid = event.calculateCentroid()
                                    val center =
                                        Offset(containerSize.width / 2f, containerSize.height / 2f)
                                    offset =
                                        clamp(
                                            nextScale,
                                            offset * factor +
                                                (centroid - center) * (1f - factor) +
                                                pan,
                                        )
                                } else {
                                    offset = clamp(nextScale, offset + pan)
                                }
                                scale = nextScale
                                if (scale > 1.01f) {
                                    onZooming(true)
                                } else {
                                    reset()
                                    active = false
                                }
                                // Consume only real two-finger traffic; single-finger events
                                // must stay unconsumed so the tap detector can still see
                                // double-tap-to-reset while zoomed.
                                if (multiTouch) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        model = model,
        contentDescription = contentDescription,
    )
}

private enum class GalleryVideoState {
    LOADING,
    UNAVAILABLE,
    NEEDS_EXTERNAL_PLAYER,
    PLAYABLE,
}

@OptIn(UnstableApi::class)
@Composable
private fun GalleryVideoPage(path: String, active: Boolean) {
    val context = LocalContext.current
    val uri = remember(path) { playableUriFor(path) }
    var state by remember(path) { mutableStateOf(GalleryVideoState.LOADING) }

    LaunchedEffect(path, active) {
        if (active && state == GalleryVideoState.LOADING) {
            state =
                when {
                    uri == null -> GalleryVideoState.UNAVAILABLE
                    // Same preflight as the player page: without it ExoPlayer silently plays a
                    // track it cannot decode as a black screen.
                    withContext(Dispatchers.IO) { hasUndecodableVideoTrack(context, uri!!) } ->
                        GalleryVideoState.NEEDS_EXTERNAL_PLAYER
                    else -> GalleryVideoState.PLAYABLE
                }
        }
    }

    when (state) {
        GalleryVideoState.UNAVAILABLE -> {
            Text(
                text = stringResource(R.string.file_unavailable),
                color = Color.White,
                modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center),
            )
        }
        GalleryVideoState.NEEDS_EXTERNAL_PLAYER -> {
            Column(
                modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = stringResource(R.string.cannot_play_here), color = Color.White)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { openExternally(context, path) }) {
                    Text(text = stringResource(R.string.open_file))
                }
            }
        }
        GalleryVideoState.PLAYABLE -> {
            if (active) {
                val player =
                    remember(uri) {
                        ExoPlayer.Builder(context)
                            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
                            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
                            .build()
                            .apply {
                                setMediaItem(MediaItem.fromUri(uri!!))
                                prepare()
                                playWhenReady = true
                            }
                    }
                DisposableEffect(player) { onDispose { player.release() } }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.seal_player_view, null, false)
                                as PlayerView)
                            .apply { useController = true }
                    },
                    update = { it.player = player },
                    onRelease = { it.player = null },
                )
            }
        }
        GalleryVideoState.LOADING -> Unit
    }
}
