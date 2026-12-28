package com.junkfood.seal.ui.page.videolist

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.page.player.hasUndecodableVideoTrack
import com.junkfood.seal.ui.page.player.openExternally
import com.junkfood.seal.ui.page.player.playableUriFor
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen swipe viewer for every file that came from one link: pictures render with Coil,
 * videos play through an inlined ExoPlayer that only exists while its page is the settled one,
 * so paging away releases the decoder instead of stacking players.
 */
@Composable
fun MediaGalleryPage(ids: List<Int>, onNavigateBack: () -> Unit) {
    var items by remember { mutableStateOf<List<DownloadedVideoInfo>>(emptyList()) }

    LaunchedEffect(ids) {
        val order = ids.withIndex().associate { (index, id) -> id to index }
        items =
            DatabaseUtil.getHistoryByIds(ids).sortedBy { order[it.id] ?: Int.MAX_VALUE }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (items.isNotEmpty()) {
            val pagerState = rememberPagerState(pageCount = { items.size })
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val item = items[page]
                if (item.isPicture()) {
                    AsyncImageImpl(
                        modifier = Modifier.fillMaxSize(),
                        model = galleryImageModel(item.videoPath),
                        contentDescription = item.displayTitle,
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    GalleryVideoPage(
                        path = item.videoPath,
                        active = pagerState.currentPage == page,
                    )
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
                Text(
                    text = stringResource(R.string.cannot_play_here),
                    color = Color.White,
                )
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
                        PlayerView(ctx).apply { useController = true }
                    },
                    update = { it.player = player },
                    onRelease = { it.player = null },
                )
            }
        }
        GalleryVideoState.LOADING -> Unit
    }
}
