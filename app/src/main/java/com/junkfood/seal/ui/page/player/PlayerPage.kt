package com.junkfood.seal.ui.page.player

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "PlayerPage"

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

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx -> PlayerView(ctx).apply { useController = true } },
        update = { it.player = player },
        onRelease = { it.player = null },
    )
}

private fun openExternally(context: Context, path: String) =
    FileUtil.openFile(path = path) {
        context.makeToast(R.string.file_unavailable)
    }

private fun playableUriFor(path: String): Uri? =
    if (path.startsWith("content://")) Uri.parse(path)
    else File(path).takeIf { it.isFile && it.length() > 0L && it.canRead() }?.let(Uri::fromFile)

/** True when a video track exists that this device has no decoder for, e.g. AV1 on Snapdragon 855. */
private fun hasUndecodableVideoTrack(context: Context, uri: Uri): Boolean {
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
