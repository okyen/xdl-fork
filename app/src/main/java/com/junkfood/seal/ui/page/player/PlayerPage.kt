package com.junkfood.seal.ui.page.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.junkfood.seal.R
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toDurationText
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "PlayerPage"

/** True when a tap at [pos] (in the container's coords) landed inside [view]. */
private fun isInside(container: View, view: View, pos: Offset): Boolean {
    val loc = IntArray(2)
    view.getLocationInWindow(loc)
    val containerLoc = IntArray(2)
    container.getLocationInWindow(containerLoc)
    val left = (loc[0] - containerLoc[0]).toFloat()
    val top = (loc[1] - containerLoc[1]).toFloat()
    return pos.x >= left && pos.x <= left + view.width && pos.y >= top && pos.y <= top + view.height
}

/** Symmetric seek step for the controller buttons; media3's default is an odd 5s back / 15s fwd. */
internal const val SEEK_INCREMENT_MS = 10_000L

/** Window default is -1 and cannot be read back as a fraction, so the first drag starts here. */
private const val DEFAULT_BRIGHTNESS = 0.5f

/** Built-in playback for a finished download, with the external player as the fallback. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerPage(path: String, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    var mediaUri by remember(path) { mutableStateOf<Uri?>(null) }
    var rejected by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        val uri = playableUriFor(path)
        when {
            uri == null -> {
                Log.w(TAG, "file unavailable for in-app playback: $path")
                rejected = true
            }
            // ExoPlayer silently drops a video track it has no decoder for and plays the audio
            // alone, which looks like a black screen and never reaches onPlayerError.
            withContext(Dispatchers.IO) { hasUndecodableVideoTrack(context, uri) } -> {
                Log.w(TAG, "no decoder for this video track: $path")
                context.makeToast(R.string.cannot_play_here)
                rejected = true
            }
            else -> mediaUri = uri
        }
    }

    // Never return early: the fallback pop can be swallowed while another app is already in
    // front, and an empty screen would then have no way out.
    if (rejected) {
        LaunchedEffect(Unit) {
            openExternally(context, path)
            onNavigateBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val uri = mediaUri
        if (uri != null && !rejected) {
            VideoSurface(
                uri = uri,
                onFailed = {
                    openExternally(context, path)
                    onNavigateBack()
                },
            )
        }
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.close),
                tint = Color.White,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(uri: Uri, onFailed: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    var playFailed by remember { mutableStateOf(false) }
    val player =
        remember(uri) {
            ExoPlayer.Builder(context)
                .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
                .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
                .build()
                .apply {
                    setMediaItem(MediaItem.fromUri(uri))
                    addListener(
                        object : Player.Listener {
                            override fun onPlayerError(error: PlaybackException) {
                                Log.e(TAG, "playback failed: ${error.errorCodeName}", error)
                                playFailed = true
                            }

                            override fun onVideoSizeChanged(videoSize: VideoSize) {
                                // Only fires once a video track is actually being decoded, which
                                // is the observable difference between playing and a black screen.
                                Log.i(
                                    TAG,
                                    "video size ${videoSize.width}x${videoSize.height}",
                                )
                            }
                        }
                    )
                    prepare()
                    playWhenReady = true
                }
        }

    DisposableEffect(player) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            player.release()
        }
    }

    LaunchedEffect(playFailed) {
        if (playFailed) onFailed()
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    // While the controller is up, its buttons / tap-to-hide / time bar are View-side: a Compose
    // overlay whose pointerInput is merely hit-tested takes over the whole event stream and the
    // AndroidView below receives nothing, consumed or not — so the gesture layer unmounts.
    var controllerVisible by remember { mutableStateOf(false) }
    val window = (context as? Activity)?.window
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    // PlayerView reports the system default as -1, which cannot be read back as a fraction, so
    // the first drag starts from a mid value instead of jumping to wherever the system sits.
    val brightness = remember { mutableFloatStateOf(systemBrightness(window)) }
    val gestureBase = remember { GestureBase() }

    // Hand the window brightness back to the system when the player leaves.
    DisposableEffect(window) { onDispose { applyBrightness(window, -1f) } }

    // Double-tap zones: left third = -10s, right third = +10s, middle = pause/play. A side seek
    // flashes a badge on that side; the middle stays quiet like YouTube's.
    var seekHud by remember { mutableStateOf<SeekHud?>(null) }
    val onDoubleTapSeek: (Float, Int) -> Unit = { x, width ->
        when {
            x < width / 3f -> {
                player.seekTo((player.currentPosition - SEEK_INCREMENT_MS).coerceAtLeast(0L))
                seekHud = SeekHud(false)
            }
            x > width * 2f / 3f -> {
                val duration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                player.seekTo((player.currentPosition + SEEK_INCREMENT_MS).coerceAtMost(duration))
                seekHud = SeekHud(true)
            }
            else -> player.playPause()
        }
    }
    LaunchedEffect(seekHud) {
        if (seekHud != null) {
            delay(700)
            seekHud = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.seal_player_view, null, false)
                        as PlayerView)
                    .apply {
                        useController = true
                        setControllerVisibilityListener(
                            object : PlayerView.ControllerVisibilityListener {
                                override fun onVisibilityChanged(visibility: Int) {
                                    controllerVisible = visibility == View.VISIBLE
                                }
                            },
                        )
                    }
                    .also { playerViewRef = it }
            },
            update = { it.player = player },
            onRelease = {
                it.player = null
                playerViewRef = null
            },
        )

        // When the controller is up, the full gesture layer must stay unmounted (a hit-tested
        // Compose layer takes over the whole stream and the View-side buttons/time bar go dead),
        // but double-tap seek/pause should still work everywhere: a slim overlay above the bottom
        // bar — where no controller button lives — keeps the double-tap alive without eating any
        // event the PlayerView needs.
        if (controllerVisible) {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .fillMaxHeight(0.82f)
                        .tapCounter(
                            // A single tap while the controller is up must hide it again (stock
                            // behavior); the overlay sits on top of PlayerView, so without this
                            // the tap would be swallowed and the bar would stick until timeout.
                            // The relocated top-right settings button also lives under this
                            // overlay — its tap must be forwarded or the gear goes dead.
                            onTap = { pos ->
                                val settings = playerViewRef?.findViewById<View>(androidx.media3.ui.R.id.exo_settings)
                                val container = playerViewRef
                                if (settings != null && container != null && pos != null &&
                                        isInside(container, settings, pos)) {
                                    // The View-side gear cannot receive the tap itself (the
                                    // overlay takes the whole stream), so replay its click here.
                                    settings.performClick()
                                } else {
                                    playerViewRef?.hideController()
                                }
                            },
                            onDoubleTap = { x, width -> onDoubleTapSeek(x, width) },
                        ),
            )
        } else {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .videoGestures(
                            onStart = {
                                gestureBase.brightness = brightness.floatValue
                                gestureBase.volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            },
                            onDrag = { kind, verticalOffset, horizontalDelta, width ->
                                when (kind) {
                                    DragKind.BRIGHTNESS -> {
                                        val next = (gestureBase.brightness + verticalOffset).coerceIn(0.02f, 1f)
                                        brightness.floatValue = next
                                        applyBrightness(window, next)
                                        hud = Hud(Icons.Outlined.BrightnessHigh, "${(next * 100).roundToInt()}%")
                                    }
                                    DragKind.VOLUME -> {
                                        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val target =
                                            (gestureBase.volume + (verticalOffset * max).roundToInt())
                                                .coerceIn(0, max)
                                        if (target != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                        }
                                        hud =
                                            Hud(
                                                Icons.Outlined.VolumeUp,
                                                "${(target.toFloat() / max * 100).roundToInt()}%",
                                            )
                                    }
                                    DragKind.SEEK -> {
                                        val seconds = horizontalDelta / width * SEEK_FULL_WIDTH_SECONDS
                                        hud =
                                            Hud(
                                                Icons.Outlined.FastForward,
                                                "${if (seconds >= 0) "+" else "-"}${
                                                    abs(seconds).toInt().toDurationText()
                                                }",
                                            )
                                    }
                                }
                            },
                            onSeekEnd = { dx, width ->
                                val delta = dx / width * SEEK_FULL_WIDTH_SECONDS
                                val duration = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                player.seekTo((player.currentPosition + (delta * 1000).toLong()).coerceIn(0L, duration))
                                hud = null
                            },
                            onIdle = { hud = null },
                        )
                        .tapCounter(
                            // Taps reach this counter unconsumed (videoGestures only consumes
                            // drags): single shows/hides the controller, double seeks by zone
                            // (left back / right forward) or pauses in the middle.
                            onTap = {
                                if (controllerVisible) playerViewRef?.hideController()
                                else playerViewRef?.showController()
                            },
                            onDoubleTap = { x, width -> onDoubleTapSeek(x, width) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                hud?.let {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(it.icon, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(it.text, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        // The seek badge lives outside the controller branch: it must render whether the
        // controller is up (slim overlay path) or hidden (full gesture path), or a double-tap
        // seek made while the controller was visible would move the video with no feedback.
        seekHud?.let { side ->
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier =
                    Modifier.align(if (side.forward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 40.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!side.forward) {
                        Icon(
                            Icons.Outlined.FastRewind,
                            contentDescription = null,
                            tint = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = (if (side.forward) "+" else "-") + "${SEEK_INCREMENT_MS / 1000}s",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (side.forward) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            Icons.Outlined.FastForward,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private const val SEEK_FULL_WIDTH_SECONDS = 60f

private enum class DragKind {
    BRIGHTNESS,
    VOLUME,
    SEEK,
}

private fun dragKindFor(downX: Float, width: Int): DragKind =
    when {
        downX < width / 3f -> DragKind.BRIGHTNESS
        downX > width * 2f / 3f -> DragKind.VOLUME
        else -> DragKind.SEEK
    }

private class Hud(val icon: androidx.compose.ui.graphics.vector.ImageVector, val text: String)

/** Side badge for a double-tap seek: which half of the screen was tapped and which way it goes. */
private class SeekHud(val forward: Boolean)

/**
 * Window in which a second tap still counts as a double tap. Deliberately wider than the system
 * ~300ms: a human "double" tap routinely lands 300-500ms after the first, and every tap outside
 * this window used to degrade into single-tap-shows-controller, which is why the seek badge so
 * often failed to appear.
 */
private const val DOUBLE_TAP_WINDOW_MS = 450L

/** Values captured when a drag begins, so each move event is measured from the same baseline. */
private class GestureBase(var brightness: Float = DEFAULT_BRIGHTNESS, var volume: Int = 0)

private fun systemBrightness(window: Window?): Float =
    window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: DEFAULT_BRIGHTNESS

private fun applyBrightness(window: Window?, value: Float) {
    val params = window?.attributes ?: return
    params.screenBrightness = value
    window.attributes = params
}

/**
 * Brightness in the left third, seek in the middle third, volume in the right third. The zone is
 * chosen from where the finger lands, not from which way it moves, so one gesture cannot flip
 * between adjusting brightness and scrubbing. Only drags are consumed here: taps stay unconsumed
 * for the tap counter layered after this modifier, which decides single (controller) vs double
 * (zone seek/pause) with the wider [DOUBLE_TAP_WINDOW_MS] instead of the system 300ms.
 */
private fun Modifier.tapCounter(
    onTap: (Offset?) -> Unit,
    onDoubleTap: (x: Float, width: Int) -> Unit,
): Modifier =
    pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            var firstUpRealtime = 0L
            var moved = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == first.id } ?: break
                if (abs(change.position.x - first.position.x) > slop ||
                    abs(change.position.y - first.position.y) > slop
                ) {
                    moved = true
                }
                if (!change.pressed) {
                    firstUpRealtime = System.currentTimeMillis()
                    break
                }
            }
            if (moved || firstUpRealtime == 0L) return@awaitEachGesture

            // Any second tap within the window makes it a double; otherwise it was a lone tap.
            // onDoubleTap fires BEFORE onTap would, and the lone-tap path deliberately waits out
            // the full window first — showing the controller 450ms late is invisible, but eating
            // the second half of a slow double-tap was not.
            var second: PointerInputChange? = null
            while (true) {
                val remaining = DOUBLE_TAP_WINDOW_MS - (System.currentTimeMillis() - firstUpRealtime)
                if (remaining <= 0L) break
                val event = withTimeoutOrNull(remaining) { awaitPointerEvent() } ?: break
                val down = event.changes.firstOrNull { it.changedToDown() }
                if (down != null) {
                    second = down
                    break
                }
            }
            if (second != null) {
                onDoubleTap(second.position.x, size.width)
                // Consume the rest of the second tap so its up-event cannot register anywhere.
                while (currentEvent.changes.any { it.pressed }) {
                    awaitPointerEvent().changes.forEach { it.consume() }
                }
            } else {
                onTap(first.position)
            }        }
    }

/**
 * Brightness in the left third, seek in the middle third, volume in the right third. The zone is
 * chosen from where the finger lands, not from which way it moves, so one gesture cannot flip
 * between adjusting brightness and scrubbing. Only drags are consumed here: taps stay unconsumed
 * for the tap detector layered after this modifier, which tells single tap (show the controller)
 * from double tap (toggle playback) by timing.
 */
private fun Modifier.videoGestures(
    onStart: (DragKind) -> Unit,
    onDrag: (kind: DragKind, verticalOffset: Float, horizontalDeltaPx: Float, width: Int) -> Unit,
    onSeekEnd: (dx: Float, width: Int) -> Unit,
    onIdle: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var kind: DragKind? = null
            var totalX = 0f
            var totalY = 0f
            var last = down.position
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val position = change.position
                totalX += position.x - last.x
                totalY += position.y - last.y
                last = position
                if (kind == null && (abs(totalX) > slop || abs(totalY) > slop)) {
                    kind = dragKindFor(down.position.x, size.width)
                    onStart(kind!!)
                }
                val active = kind
                if (active != null) {
                    change.consume()
                    // A vertical wiggle inside the seek column is not a scrub; showing "+0s" for
                    // it would only make the gesture feel unreliable.
                    if (active != DragKind.SEEK || abs(totalX) >= abs(totalY)) {
                        // Vertical is reported as an offset from where the drag started, so
                        // repeated move events cannot compound on top of a value they already
                        // changed.
                        onDrag(active, -totalY / size.height, totalX, size.width)
                    }
                }
            }
            when (kind) {
                DragKind.SEEK -> onSeekEnd(totalX, size.width)
                else -> onIdle()
            }
        }
    }


internal fun openExternally(context: Context, path: String) =
    FileUtil.openFile(path = path) {
        context.makeToast(R.string.file_unavailable)
    }

private fun ExoPlayer.playPause() {
    if (isPlaying) pause() else play()
}

internal fun playableUriFor(path: String): Uri? =
    if (path.startsWith("content://")) Uri.parse(path)
    else File(path).takeIf { it.isFile && it.length() > 0L && it.canRead() }?.let(Uri::fromFile)

/** True when a video track exists that this device has no decoder for, e.g. AV1 on Snapdragon 855. */
internal fun hasUndecodableVideoTrack(context: Context, uri: Uri): Boolean {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(context, uri, null)
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        (0 until extractor.trackCount).any { i ->
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            mime.startsWith("video/") && codecs.findDecoderForFormat(format) == null
        }
    } catch (e: Exception) {
        Log.w(TAG, "decoder preflight failed for $uri", e)
        true
    } finally {
        extractor.release()
    }
}
