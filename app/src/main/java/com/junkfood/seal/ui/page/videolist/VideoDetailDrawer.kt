@file:OptIn(ExperimentalMaterialApi::class)

package com.junkfood.seal.ui.page.videolist

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ModalBottomSheetState
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.FilledTonalButtonWithIcon
import com.junkfood.seal.ui.component.LongTapTextButton
import com.junkfood.seal.ui.component.OutlinedButtonWithIcon
import com.junkfood.seal.ui.component.SealModalBottomSheetM2
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.ToastUtil

@Composable
fun VideoDetailDrawer(
    sheetState: ModalBottomSheetState,
    info: DownloadedVideoInfo,
    isFileAvailable: Boolean = true,
    // Every file of the card this drawer was opened from; empty falls back to this row's file.
    sharePaths: List<String>? = null,
    onDismissRequest: () -> Unit = {},
    onDelete: () -> Unit = {},
    onOpenFile: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val view = LocalView.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    BackHandler(sheetState.targetValue == ModalBottomSheetValue.Expanded) { onDismissRequest() }

    val onReDownload =
        remember(info) {
            {
                context.startActivity(
                    Intent().apply {
                        action = Intent.ACTION_SEND
                        setPackage(context.packageName)
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, info.videoUrl)
                    }
                )
            }
        }

    val shareTitle = stringResource(id = R.string.share)
    with(info) {
        VideoDetailDrawerImpl(
            sheetState = sheetState,
            title = displayTitle,
            author = videoAuthor,
            url = videoUrl,
            isFileAvailable = isFileAvailable,
            onReDownload = onReDownload,
            onDismissRequest = onDismissRequest,
            onDelete = {
                view.slightHapticFeedback()
                onDismissRequest()
                onDelete()
            },
            onOpenLink = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                onDismissRequest()
                uriHandler.openUri(videoUrl)
            },
            onShareFile = {
                view.slightHapticFeedback()
                FileUtil.createIntentForSharingFiles(sharePaths ?: listOf(videoPath))
                    ?.runCatching {
                        context.startActivity(Intent.createChooser(this, shareTitle))
                    }
            },
            onOpenFile = onOpenFile,
            onCopyLink = {
                clipboardManager.setText(AnnotatedString(videoUrl))
                ToastUtil.makeToast(context.getString(R.string.link_copied))
                onDismissRequest()
            },
            onCopyAll = {
                // Records taken before the description column existed fall back to the title,
                // which the extractor truncates; the link is appended either way.
                val body = videoDescription.ifBlank { videoTitle }
                clipboardManager.setText(
                    AnnotatedString(
                        listOf(body, videoUrl).filter { it.isNotBlank() }.joinToString("\n")
                    )
                )
                ToastUtil.makeToast(context.getString(R.string.info_copied))
                onDismissRequest()
            },
        )
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DrawerPreview() {
    SealTheme {
        VideoDetailDrawerImpl(
            sheetState =
                ModalBottomSheetState(
                    ModalBottomSheetValue.Expanded,
                    density = LocalDensity.current,
                ),
            onReDownload = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailDrawerImpl(
    sheetState: ModalBottomSheetState =
        ModalBottomSheetState(ModalBottomSheetValue.Hidden, density = LocalDensity.current),
    title: String = stringResource(id = R.string.video_title_sample_text),
    author: String = stringResource(id = R.string.video_creator_sample_text),
    url: String = "https://www.example.com",
    onDismissRequest: () -> Unit = {},
    isFileAvailable: Boolean = true,
    onReDownload: (() -> Unit) = {},
    onDelete: () -> Unit = {},
    onOpenLink: () -> Unit = {},
    onOpenFile: () -> Unit = {},
    onCopyLink: () -> Unit = {},
    onCopyAll: () -> Unit = {},
    onShareFile: () -> Unit = {},
) {
    SealModalBottomSheetM2(sheetState = sheetState, contentPadding = PaddingValues(vertical = 8.dp), sheetContent = {
        // Reference app measures 56dp full-width rows with a leading icon, no header block.
        if (isFileAvailable) {
            SheetActionRow(Icons.Outlined.PlayArrow, stringResource(R.string.open_file), onOpenFile)
        }
        SheetActionRow(Icons.Outlined.ContentCopy, stringResource(R.string.copy_link), onCopyLink)
        SheetActionRow(Icons.Outlined.Article, stringResource(R.string.copy_all), onCopyAll)
        SheetActionRow(
            Icons.Outlined.OpenInNew,
            stringResource(R.string.open_source_post),
            onOpenLink,
        )
        if (isFileAvailable) {
            SheetActionRow(Icons.Outlined.Share, stringResource(R.string.share), onShareFile)
        } else {
            SheetActionRow(
                Icons.Outlined.FileDownload,
                stringResource(R.string.redownload),
                onReDownload,
            )
        }
        SheetActionRow(Icons.Outlined.Delete, stringResource(R.string.delete), onDelete)
    })
}

@Composable
private fun SheetActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
