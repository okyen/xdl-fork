package com.junkfood.seal.ui.page.downloadv2

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalVideoPlayerLauncher
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toDurationText
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import org.koin.compose.koinInject
import java.io.File

/**
 * Task row actions, shared by the home page and the downloads page now that the queue is shown
 * on the latter.
 */
@Composable
fun rememberTaskActionPoster(): (Task, UiAction) -> Unit {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val playVideo = LocalVideoPlayerLauncher.current
    val downloader: DownloaderV2 = koinInject()

    return { task, action ->
        view.slightHapticFeedback()
        when (action) {
            UiAction.Cancel -> downloader.cancel(task)
            UiAction.Delete -> downloader.remove(task)
            UiAction.Resume -> downloader.restart(task)
            is UiAction.CopyErrorReport -> {
                clipboardManager.setText(
                    AnnotatedString(getErrorReport(action.throwable, task.url))
                )
                context.makeToast(R.string.error_copied)
            }
            UiAction.CopyVideoURL -> {
                clipboardManager.setText(AnnotatedString(task.url))
                context.makeToast(R.string.link_copied)
            }
            is UiAction.OpenFile -> {
                action.filePath?.let { playVideo(it) }
            }
            is UiAction.OpenThumbnailURL -> uriHandler.openUri(action.url)
            is UiAction.OpenVideoURL -> uriHandler.openUri(action.url)
            is UiAction.ShareFile -> {
                val shareTitle = context.getString(R.string.share)
                FileUtil.createIntentForSharingFile(action.filePath)?.let {
                    context.startActivity(Intent.createChooser(it, shareTitle))
                }
            }
        }
    }
}

/**
 * Tasks that still need attention, rendered in the same row anatomy as the history list so the
 * downloads page reads as one column. A completed task disappears once its link reaches the
 * history table, which is what used to show the same video twice.
 */
fun LazyListScope.taskQueueItems(
    tasks: List<Pair<Task, Task.State>>,
    historyUrls: Set<String>,
    onActionPost: (Task, UiAction) -> Unit,
    onMore: (Task) -> Unit,
) {
    val visible =
        tasks
            .filterNot { (task, state) ->
                val completed = state.downloadState as? Task.DownloadState.Completed
                // Deleting the history row must not bring the task back as a "downloaded" link to
                // a file that no longer exists, so a record-less task stays visible only while its
                // file is still on disk.
                completed != null &&
                    (historyUrls.contains(DatabaseUtil.normalizeUrl(task.url)) ||
                        completed.filePath?.let { File(it).exists() } != true)
            }
            .sortedBy { it.second.downloadState }
    if (visible.isEmpty()) return
    items(items = visible, key = { "task_" + it.first.id }) { (task, state) ->
        TaskRow(
            viewState = state.viewState,
            downloadState = state.downloadState,
            onOpen = {
                (state.downloadState as? Task.DownloadState.Completed)?.filePath?.let {
                    onActionPost(task, UiAction.OpenFile(it))
                }
            },
            onMore = { onMore(task) },
        )
    }
}

@Composable
private fun TaskRow(
    viewState: Task.ViewState,
    downloadState: Task.DownloadState,
    onOpen: () -> Unit,
    onMore: () -> Unit,
) {
    val running = downloadState as? Task.DownloadState.Running
    val durationText = viewState.duration.takeIf { it > 0 }?.toDurationText()
    val uploader = viewState.uploader.ifBlank { viewState.extractorKey }
    val title = viewState.title.ifBlank { viewState.url }

    Row(
        modifier = Modifier.fillMaxWidth().height(108.dp).clickable(onClick = onOpen),
    ) {
        Box(
            modifier =
                Modifier.padding(start = 16.dp, top = 8.dp)
                    .size(90.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            viewState.thumbnailUrl?.let {
                AsyncImageImpl(
                    modifier = Modifier.fillMaxWidth().height(90.dp),
                    model = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            }
            if (running != null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    strokeWidth = 3.dp,
                    progress = { running.progress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            if (!durationText.isNullOrEmpty() && running == null) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = durationText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Box(
            modifier =
                Modifier.padding(start = 16.dp, top = 8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = uploader.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp).weight(1f)) {
            Text(
                text = uploader,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ListItemStateText(modifier = Modifier, downloadState = downloadState)
                if (running != null && running.progressText.isNotBlank()) {
                    Text(
                        text = running.progressText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Box(
            modifier = Modifier.width(48.dp).padding(top = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = onMore) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.show_more_actions),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskQueueSheet(
    task: Task?,
    state: Task.State?,
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    onActionPost: (Task, UiAction) -> Unit,
) {
    if (task == null || state == null) return
    SealModalBottomSheet(
        sheetState = sheetState,
        contentPadding = PaddingValues(),
        onDismissRequest = onDismissRequest,
    ) {
        SheetContent(
            task = task,
            downloadState = state.downloadState,
            viewState = state.viewState,
            onDismissRequest = onDismissRequest,
            onActionPost = onActionPost,
        )
    }
}
/**
 * The reference app keeps the latest download on the home page right under the buttons, so the
 * user gets feedback without leaving the tab: 88dp thumbnail with a 52dp play/progress circle,
 * then a 32dp avatar, the uploader and two lines of the post text.
 */
@Composable
fun HomeTaskCard(
    viewState: Task.ViewState,
    downloadState: Task.DownloadState?,
    onClick: () -> Unit,
) {
    val running =
        downloadState as? Task.DownloadState.Running ?: downloadState as? Task.DownloadState.FetchingInfo
    val uploader = viewState.uploader.ifBlank { viewState.extractorKey }
    val title = viewState.title.ifBlank { viewState.url }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .height(88.dp)
                .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.size(88.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            viewState.thumbnailUrl?.let {
                AsyncImageImpl(
                    modifier = Modifier.fillMaxWidth().height(88.dp),
                    model = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            }
            if (running != null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(52.dp),
                    strokeWidth = 4.dp,
                    progress = {
                        (downloadState as? Task.DownloadState.Running)?.progress ?: 0f
                    },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            } else {
                FilledIconButton(
                    onClick = onClick,
                    modifier = Modifier.size(52.dp),
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, stringResource(R.string.open_file))
                }
            }
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = uploader.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = uploader,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                modifier = Modifier.padding(top = 6.dp),
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
