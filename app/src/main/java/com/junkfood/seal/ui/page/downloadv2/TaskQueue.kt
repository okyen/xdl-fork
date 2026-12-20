package com.junkfood.seal.ui.page.downloadv2

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import org.koin.compose.koinInject

/**
 * Task row actions, shared by the home page and the downloads page now that the queue is shown
 * on the latter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberTaskActionPoster(): (Task, UiAction) -> Unit {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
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
                action.filePath?.let {
                    FileUtil.openFile(path = it) { context.makeToast(R.string.file_unavailable) }
                }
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
 * Queued, running and failed tasks above the download history, in whichever row style the page
 * is using.
 */
fun LazyListScope.taskQueueItems(
    tasks: List<Pair<Task, Task.State>>,
    isCardView: Boolean,
    onActionPost: (Task, UiAction) -> Unit,
    onMore: (Task) -> Unit,
) {
    if (tasks.isEmpty()) return
    items(items = tasks, key = { "task_" + it.first.id }) { (task, state) ->
        if (isCardView) {
            VideoCardV2(
                modifier = Modifier.padding(bottom = 20.dp),
                viewState = state.viewState,
                actionButton = {
                    ActionButton(modifier = Modifier, downloadState = state.downloadState) {
                        onActionPost(task, it)
                    }
                },
                stateIndicator = {
                    CardStateIndicator(modifier = Modifier, downloadState = state.downloadState)
                },
                onButtonClick = { onMore(task) },
            )
        } else {
            VideoListItem(
                modifier = Modifier.padding(bottom = 16.dp),
                viewState = state.viewState,
                stateIndicator = {
                    ListItemStateText(
                        modifier = Modifier.padding(top = 3.dp),
                        downloadState = state.downloadState,
                    )
                },
                onButtonClick = { onMore(task) },
            )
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
