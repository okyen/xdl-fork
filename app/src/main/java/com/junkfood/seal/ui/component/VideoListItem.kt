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
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.util.toDurationText
import com.junkfood.seal.util.toFileSizeText

private const val AUDIO_REGEX = "\\.(mp3|aac|opus|m4a|flac|wav)"

/** What a history card represents, driving the corner icons and the play affordance. */
enum class MediaKind {
    AUDIO,
    VIDEO,
    PICTURE,
    MIXED,
}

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

/**
 * The corner badge on a thumbnail: one type icon, two icons for a picture+video mix, plus the
 * item count once a link produced more than one file.
 */
@Composable
private fun MediaKindBadge(
    kind: MediaKind,
    itemCount: Int,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
) {
    val pictureDescription = stringResource(R.string.pictures)
    val videoDescription = stringResource(R.string.video)
    val audioDescription = stringResource(R.string.audio)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (kind == MediaKind.MIXED) {
            Icon(
                modifier = Modifier.size(iconSize),
                imageVector = Icons.Outlined.Image,
                tint = Color.White,
                contentDescription = pictureDescription,
            )
            Icon(
                modifier = Modifier.size(iconSize),
                imageVector = Icons.Rounded.Videocam,
                tint = Color.White,
                contentDescription = videoDescription,
            )
        } else {
            val (icon, description) =
                when (kind) {
                    MediaKind.AUDIO -> Icons.Outlined.MusicNote to audioDescription
                    MediaKind.PICTURE -> Icons.Outlined.Image to pictureDescription
                    else -> Icons.Rounded.Videocam to videoDescription
                }
            Icon(
                modifier = Modifier.size(iconSize),
                imageVector = icon,
                tint = Color.White,
                contentDescription = description,
            )
        }
        if (itemCount > 1) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = Color.Black.copy(alpha = 0.68f),
            ) {
                Text(
                    text = itemCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

/** Offsetting layers peeking out from behind the cover of a multi-file group. */
@Composable
private fun StackedLayers(
    modifier: Modifier = Modifier,
    itemCount: Int,
    shape: androidx.compose.ui.graphics.Shape,
) {
    val layerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    if (itemCount > 2) {
        Box(
            modifier =
                modifier
                    .padding(start = 8.dp, bottom = 8.dp)
                    .clip(shape)
                    .background(layerColor.copy(alpha = 0.6f))
        )
    }
    if (itemCount > 1) {
        Box(
            modifier =
                modifier
                    .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 4.dp)
                    .clip(shape)
                    .background(layerColor)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCompactRow(
    modifier: Modifier = Modifier,
    title: String = "",
    author: String = "",
    thumbnailUrl: String = "",
    videoPath: String = "",
    mediaKind: MediaKind =
        if (videoPath.contains(Regex(AUDIO_REGEX))) MediaKind.AUDIO else MediaKind.VIDEO,
    itemCount: Int = 1,
    duration: Int? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onShowContextMenu: () -> Unit = {},
    isSelectEnabled: () -> Boolean = { false },
    isSelected: () -> Boolean = { false },
    onSelect: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val durationText = duration?.takeIf { it > 0 }?.toDurationText()
    val stacked = itemCount > 1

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
                    .size(90.dp),
        ) {
            if (stacked) {
                StackedLayers(
                    modifier = Modifier.matchParentSize(),
                    itemCount = itemCount,
                    shape = MaterialTheme.shapes.extraSmall,
                )
            }
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .let { if (stacked) it.padding(top = 8.dp, end = 8.dp) else it }
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                AsyncImageImpl(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
                MediaKindBadge(
                    kind = mediaKind,
                    itemCount = itemCount,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    iconSize = 18.dp,
                )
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
    mediaKind: MediaKind =
        if (videoPath.contains(Regex(AUDIO_REGEX))) MediaKind.AUDIO else MediaKind.VIDEO,
    itemCount: Int = 1,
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
    val durationText = duration?.takeIf { it > 0 }?.toDurationText()
    val stacked = itemCount > 1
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
                    .fillMaxWidth()
                    .aspectRatio(270f / 190f, matchHeightConstraintsFirst = true)
                    .clickable(onClick = onClick, onClickLabel = stringResource(R.string.open_file)),
        ) {
            if (stacked) {
                StackedLayers(
                    modifier = Modifier.matchParentSize(),
                    itemCount = itemCount,
                    shape = RoundedCornerShape(12.dp),
                )
            }
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .let { if (stacked) it.padding(top = 8.dp, end = 8.dp) else it }
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImageImpl(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
                // Pictures have nothing to play, so the button only makes sense when the group
                // contains at least one video.
                if (mediaKind == MediaKind.VIDEO || mediaKind == MediaKind.MIXED) {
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
                MediaKindBadge(
                    kind = mediaKind,
                    itemCount = itemCount,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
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
