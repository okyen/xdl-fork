package com.junkfood.seal.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.util.toDurationText
import com.junkfood.seal.util.toFileSizeText

private const val AUDIO_REGEX = "\\.(mp3|aac|opus|m4a|flac|wav)"

@Composable
@Preview
fun MediaListItemPreview() {
    MaterialTheme() {
        Surface() {
            MediaListItem(
                title = stringResource(id = R.string.video_title_sample_text),
                author = stringResource(id = (R.string.video_creator_sample_text)),
                videoFileSize = 5678 * 1024 * 1024L,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaListItem(
    modifier: Modifier = Modifier,
    title: String = "",
    author: String = "",
    thumbnailUrl: String = "",
    videoPath: String = "",
    videoUrl: String = "",
    videoFileSize: Long = 0L,
    isSelectEnabled: () -> Boolean = { false },
    isSelected: () -> Boolean = { false },
    onSelect: () -> Unit = {},
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onShowContextMenu: () -> Unit = {},
) {
    val isAudio = videoPath.contains(Regex(AUDIO_REGEX))
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val isFileAvailable = videoFileSize != 0L
    val fileSizeText = videoFileSize.toFileSizeText()

    Box(
        modifier =
            with(modifier) {
                    if (!isSelectEnabled())
                        combinedClickable(
                            enabled = true,
                            onClick = { onClick() },
                            onClickLabel = stringResource(R.string.open_file),
                            onLongClick = {
                                onLongClick()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onLongClickLabel = stringResource(R.string.multiselect_mode),
                        )
                    else selectable(selected = isSelected(), onClick = onSelect)
                }
                .fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            AnimatedVisibility(
                modifier = Modifier.align(Alignment.CenterVertically),
                visible = isSelectEnabled(),
            ) {
                Checkbox(
                    modifier = Modifier.padding(start = 4.dp, end = 16.dp),
                    checked = isSelected(),
                    onCheckedChange = null,
                )
            }
            MediaImage(modifier = Modifier, imageModel = thumbnailUrl, isAudio = isAudio)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.Top,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (author != "null")
                    Text(
                        modifier = Modifier.padding(top = 3.dp),
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                Text(
                    modifier = Modifier.padding(top = 3.dp),
                    text =
                        if (isFileAvailable) fileSizeText else stringResource(R.string.unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                        with(MaterialTheme.colorScheme) {
                            if (isFileAvailable) onSurfaceVariant else error
                        },
                    maxLines = 1,
                )
            }
        }
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.BottomEnd),
            visible = !isSelectEnabled(),
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(100)),
        ) {
            IconButton(modifier = Modifier.clearAndSetSemantics {}, onClick = onShowContextMenu) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(id = R.string.show_more_actions),
                )
            }
        }
    }
}

@Composable
fun MediaImage(
    modifier: Modifier = Modifier,
    imageModel: String,
    isAudio: Boolean = false,
    contentDescription: String? = null,
) {
    AsyncImageImpl(
        modifier =
            modifier
                .height(90.dp)
                .aspectRatio(if (!isAudio) 16f / 9f else 1f, matchHeightConstraintsFirst = true)
                .clip(MaterialTheme.shapes.extraSmall),
        model = imageModel,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
    )
}

//
// Measured against the reference app on a 360dp-wide screen: 90dp square thumbnail at 16dp,
// 32dp avatar at 122dp, author at 170dp, 108dp row pitch, actions hidden behind the row menu.
//
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCompactRow(
    modifier: Modifier = Modifier,
    title: String = "",
    author: String = "",
    thumbnailUrl: String = "",
    videoPath: String = "",
    duration: Int? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onShowContextMenu: () -> Unit = {},
    isSelectEnabled: () -> Boolean = { false },
    isSelected: () -> Boolean = { false },
    onSelect: () -> Unit = {},
) {
    val isAudio = videoPath.contains(Regex(AUDIO_REGEX))
    val haptic = LocalHapticFeedback.current
    val durationText = duration?.takeIf { it > 0 }?.toDurationText()

    Row(
        modifier =
            with(modifier.fillMaxWidth().height(108.dp)) {
                    if (isSelected())
                        background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                    else this
                }
                .combinedClickable(
                    onClick = { if (isSelectEnabled()) onSelect() else onClick() },
                    onClickLabel = stringResource(R.string.open_file),
                    onLongClick = {
                        onLongClick()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onLongClickLabel = stringResource(R.string.multiselect_mode),
                ),
    ) {
        Box(
            modifier =
                Modifier.padding(start = 16.dp, top = 8.dp)
                    .size(90.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            AsyncImageImpl(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
            )
            if (!isAudio) {
                Icon(
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp),
                    imageVector = Icons.Rounded.Videocam,
                    tint = Color.White,
                    contentDescription = null,
                )
            }
            if (!durationText.isNullOrEmpty()) {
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
                text = author.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp).weight(1f)) {
            Text(
                text = author,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
        }
        Box(modifier = Modifier.padding(top = 8.dp), contentAlignment = Alignment.Center) {
            if (isSelectEnabled()) {
                Checkbox(checked = isSelected(), onCheckedChange = { onSelect() })
            } else {
                IconButton(onClick = onShowContextMenu) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                    )
                }
            }
        }
    }
}

//
// History row as a post card: uploader line, large thumbnail with play, duration and
// type overlays, then the actions inline instead of hidden behind a menu.
//
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaHistoryCard(
    modifier: Modifier = Modifier,
    title: String = "",
    author: String = "",
    thumbnailUrl: String = "",
    videoPath: String = "",
    videoFileSize: Long = 0L,
    duration: Int? = null,
    onClick: () -> Unit = {},
    onCopyLink: () -> Unit = {},
    onOpenSource: () -> Unit = {},
    onShare: () -> Unit = {},
    onDelete: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onShowContextMenu: () -> Unit = {},
    isSelectEnabled: () -> Boolean = { false },
    isSelected: () -> Boolean = { false },
    onSelect: () -> Unit = {},
) {
    val isAudio = videoPath.contains(Regex(AUDIO_REGEX))
    val durationText = duration?.takeIf { it > 0 }?.toDurationText()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .let {
                    if (isSelected())
                        it.padding(horizontal = 4.dp).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))
                            .padding(horizontal = 8.dp)
                    else it
                },
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth().combinedClickable(
                    onClick = { if (isSelectEnabled()) onSelect() },
                    onLongClick = onLongClick,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The uploader avatar never reaches the history table, so an initial stands in.
            Box(
                modifier =
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = author.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = author,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelectEnabled()) {
                Checkbox(checked = isSelected(), onCheckedChange = { onSelect() })
            } else {
                IconButton(onClick = onShowContextMenu) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // The reference thumbnail lines up with the text column rather than the card edge.
        Box(
            modifier =
                Modifier.padding(start = 56.dp, end = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(onClick = onClick, onClickLabel = stringResource(R.string.open_file)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImageImpl(
                modifier =
                    Modifier.fillMaxWidth().aspectRatio(
                        270f / 190f,
                        matchHeightConstraintsFirst = true,
                    ),
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
            )
            if (!isAudio) {
                FilledIconButton(
                    onClick = onClick,
                    modifier = Modifier.size(56.dp),
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.open_file),
                    )
                }
            }
            Icon(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp),
                imageVector =
                    if (isAudio) Icons.Outlined.MusicNote else Icons.Rounded.Videocam,
                tint = Color.White,
                contentDescription = stringResource(if (isAudio) R.string.audio else R.string.video),
            )
            if (!durationText.isNullOrEmpty()) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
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
        if (videoFileSize > 0L) {
            Spacer(Modifier.height(6.dp))
            Text(
                modifier = Modifier.padding(start = 56.dp),
                text = videoFileSize.toFileSizeText(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 44.dp),
            horizontalArrangement = Arrangement.Start,
        ) {
            IconButton(modifier = Modifier.weight(1f), onClick = onCopyLink) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.copy),
                )
            }
            IconButton(modifier = Modifier.weight(1f), onClick = onOpenSource) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.open_source_post),
                )
            }
            IconButton(modifier = Modifier.weight(1f), onClick = onShare) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share),
                )
            }
            IconButton(modifier = Modifier.weight(1f), onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete),
                )
            }
        }
    }
}
