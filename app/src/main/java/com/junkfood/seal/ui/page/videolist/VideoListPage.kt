package com.junkfood.seal.ui.page.videolist

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil
import com.junkfood.seal.database.backup.BackupUtil.BackupDestination.Clipboard
import com.junkfood.seal.database.backup.BackupUtil.BackupDestination.File
import com.junkfood.seal.database.backup.BackupUtil.toJsonString
import com.junkfood.seal.database.backup.BackupUtil.toURLListString
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalMediaGalleryLauncher
import com.junkfood.seal.ui.common.LocalVideoPlayerLauncher
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.CheckBoxItem
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.MediaCompactRow
import com.junkfood.seal.ui.component.MediaHistoryCard
import com.junkfood.seal.ui.component.MediaKind
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.page.downloadv2.TaskQueueSheet
import com.junkfood.seal.ui.page.downloadv2.rememberTaskActionPoster
import com.junkfood.seal.ui.page.downloadv2.taskQueueItems
import com.junkfood.seal.ui.svg.DynamicColorImageVectors
import com.junkfood.seal.ui.svg.drawablevectors.videoSteaming
import com.junkfood.seal.util.AUDIO_REGEX
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.HISTORY_CARD_VIEW
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateValue
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.PreferenceUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

fun DownloadedVideoInfo.isAudioFile(): Boolean = videoPath.contains(Regex(AUDIO_REGEX))

fun DownloadedVideoInfo.isVideoFile(): Boolean = !isAudioFile() && !isPicture()

fun DownloadedVideoInfo.filterByType(
    videoFilter: Boolean = false,
    audioFilter: Boolean = false,
    pictureFilter: Boolean = false,
): Boolean {
    return when {
        audioFilter -> isAudioFile()
        pictureFilter -> isPicture()
        videoFilter -> isVideoFile()
        else -> true
    }
}

fun DownloadedVideoInfo.filterSort(
    viewState: VideoListViewModel.VideoListViewState,
    filterSet: Set<String>,
): Boolean {
    return filterByType(
        videoFilter = viewState.videoFilter,
        audioFilter = viewState.audioFilter,
        pictureFilter = viewState.pictureFilter,
    ) && filterByExtractor(filterSet.elementAtOrNull(viewState.activeFilterIndex))
}

fun DownloadedVideoInfo.filterByExtractor(extractor: String?): Boolean {
    return extractor.isNullOrEmpty() || (this.extractor == extractor)
}

private const val TAG = "VideoListPage"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListPage(viewModel: VideoListViewModel = koinViewModel()) {
    val viewState by viewModel.stateFlow.collectAsStateWithLifecycle()
    val fullVideoList by viewModel.videoListFlow.collectAsStateWithLifecycle(emptyList())
    val searchedVideoList by
        viewModel.searchedVideoListFlow.collectAsStateWithLifecycle(emptyList())

    val videoList = if (viewState.isSearching) searchedVideoList else fullVideoList
    val filterSet by viewModel.filterSetFlow.collectAsState(mutableSetOf())

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val scope = rememberCoroutineScope()
    val softKeyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val playVideo = LocalVideoPlayerLauncher.current

    val fileSizeMap by
        viewModel.fileSizeMapFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val durationMap by
        viewModel.durationMapFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    var isCardView by remember { mutableStateOf(HISTORY_CARD_VIEW.getBoolean()) }
    // Without skipHalfExpanded the sheet stops at half height and clips the last action row.
    val sheetState = rememberModalBottomSheetState(
        initialValue = ModalBottomSheetValue.Hidden,
        skipHalfExpanded = true,
    )
    val downloader: DownloaderV2 = koinInject()
    val taskStateMap = downloader.getTaskStateMap()
    val taskSheetState =
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var selectedTask by remember { mutableStateOf<Task?>(null) }
    val postTaskAction = rememberTaskActionPoster()
    val hostState = remember { SnackbarHostState() }

    var currentVideoInfo by remember { mutableStateOf(DownloadedVideoInfo()) }

    var isSelectEnabled by remember { mutableStateOf(false) }
    var showRemoveMultipleItemsDialog by remember { mutableStateOf(false) }

    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()

    @Composable
    fun FilterChips(modifier: Modifier = Modifier) {
        Row(modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            Row(modifier = Modifier.padding(horizontal = 8.dp)) {
                VideoFilterChip(
                    selected = viewState.videoFilter,
                    onClick = { viewModel.clickVideoFilter() },
                    label = stringResource(id = R.string.video),
                )

                VideoFilterChip(
                    selected = viewState.pictureFilter,
                    onClick = { viewModel.clickPictureFilter() },
                    label = stringResource(id = R.string.pictures),
                )

                VideoFilterChip(
                    selected = viewState.audioFilter,
                    onClick = { viewModel.clickAudioFilter() },
                    label = stringResource(id = R.string.audio),
                )
                if (filterSet.size > 1) {
                    VerticalDivider(
                        modifier =
                            Modifier.padding(horizontal = 6.dp)
                                .height(24.dp)
                                .width(1f.dp)
                                .align(Alignment.CenterVertically),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                    )
                    for (i in 0 until filterSet.size) {
                        VideoFilterChip(
                            selected = viewState.activeFilterIndex == i,
                            onClick = { viewModel.clickExtractorFilter(i) },
                            label = filterSet.elementAt(i),
                        )
                    }
                }
            }
        }
    }

    val selectedItemIds = remember(videoList, viewState) { mutableStateListOf<Int>() }

    var currentGroup by remember { mutableStateOf<MediaGroup?>(null) }

    val openGallery = LocalMediaGalleryLauncher.current
    // A group opens as a swipeable pager; a lone picture also gets the in-app viewer, while a
    // single video or audio file keeps the player page.
    val openMedia: (MediaGroup) -> Unit = { group ->
        if (group.itemCount > 1 || group.kind == MediaKind.PICTURE) {
            openGallery(group.items.map { it.id })
        } else {
            playVideo(group.cover.videoPath)
        }
    }
    val sharePaths: (List<String>) -> Unit = { paths ->
        FileUtil.createIntentForSharingFiles(paths)?.runCatching {
            context.startActivity(
                Intent.createChooser(this, context.getString(R.string.share))
            )
        }
    }

    LaunchedEffect(isSelectEnabled) {
        if (!isSelectEnabled) {
            delay(200)
            selectedItemIds.clear()
        }
    }

    val selectedVideoCount =
        videoList.count { info ->
            selectedItemIds.contains(info.id) && info.filterByType(videoFilter = true)
        }
    val selectedPictureCount =
        videoList.count { info -> selectedItemIds.contains(info.id) && info.isPicture() }
    val selectedAudioCount =
        videoList.count { info ->
            selectedItemIds.contains(info.id) && info.filterByType(audioFilter = true)
        }

    val selectedFileSizeSum by
        remember(fileSizeMap) {
            derivedStateOf {
                selectedItemIds.fold(0L) { acc: Long, id: Int ->
                    acc + fileSizeMap.getOrElse(id) { 0L }
                }
            }
        }

    val mediaGroups = remember(videoList) { groupMedia(videoList) }
    val visibleGroups =
        mediaGroups.filter { group -> group.items.any { it.filterSort(viewState, filterSet) } }
    val visibleItemCount = visibleGroups.sumOf { it.itemCount }

    val checkBoxState by
        remember(visibleItemCount) {
            derivedStateOf {
                if (selectedItemIds.isEmpty()) ToggleableState.Off
                else if (selectedItemIds.size == visibleItemCount) ToggleableState.On
                else ToggleableState.Indeterminate
            }
        }

    var showRemoveDialog by remember { mutableStateOf(false) }
    var showBottomSheet by remember { mutableStateOf(false) }

    BackHandler(isSelectEnabled || viewState.isSearching) {
        if (isSelectEnabled) {
            isSelectEnabled = false
        } else {
            viewModel.toggleSearch(false)
        }
    }

    LaunchedEffect(sheetState.targetValue, isSelectEnabled) {
        if (showBottomSheet || isSelectEnabled) {
            softKeyboardController?.hide()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        modifier = Modifier,
                        text =
                            if (isSelectEnabled)
                                stringResource(
                                    R.string.selected_item_count,
                                    selectedItemIds.size,
                                )
                            else stringResource(R.string.downloads_history),
                    )
                },

                actions = {
                    // While picking, the bar keeps only the back arrow and the count, like the
                    // reference app; search / layout / overflow mean nothing then.
                    if (!isSelectEnabled) {
                        Row {
                        if (fullVideoList.isNotEmpty()) {
                            IconToggleButton(
                                modifier = Modifier,
                                onCheckedChange = {
                                    view.slightHapticFeedback()
                                    viewModel.toggleSearch(it)
                                    if (it) {
                                        scope.launch {
                                            delay(50)
                                            lazyListState.animateScrollToItem(0)
                                        }
                                    }
                                },
                                checked = viewState.isSearching,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = stringResource(R.string.search),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                isCardView = !isCardView
                                PreferenceUtil.updateValue(HISTORY_CARD_VIEW, isCardView)
                            },
                        ) {
                            Icon(
                                imageVector =
                                    if (isCardView) Icons.AutoMirrored.Outlined.List
                                    else Icons.Outlined.GridView,
                                contentDescription =
                                    stringResource(
                                        if (isCardView) R.string.list_view else R.string.card_view
                                    ),
                            )
                        }
                        var expanded by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                            IconButton(onClick = { expanded = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription =
                                        stringResource(id = R.string.show_more_actions),
                                )
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                            ) {
                                if (visibleItemCount > 0) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector =
                                                    Icons.AutoMirrored.Outlined.DriveFileMove,
                                                contentDescription = null,
                                            )
                                        },
                                        text = {
                                            Text(text = stringResource(id = R.string.export_backup))
                                        },
                                        onClick = {
                                            showExportDialog = true
                                            expanded = false
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Restore,
                                            contentDescription = null,
                                        )
                                    },
                                    text = {
                                        Text(text = stringResource(id = R.string.import_backup))
                                    },
                                    onClick = {
                                        showImportDialog = true
                                        expanded = false
                                    },
                                )
                            }
                        }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            AnimatedVisibility(
                isSelectEnabled,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                BottomAppBar(modifier = Modifier) {
                    val selectAllText = stringResource(R.string.select_all)
                    TriStateCheckbox(
                        modifier = Modifier.semantics { this.contentDescription = selectAllText },
                        state = checkBoxState,
                        onClick = {
                            view.slightHapticFeedback()
                            when (checkBoxState) {
                                ToggleableState.On -> selectedItemIds.clear()
                                else -> {
                                    // Selection follows the cards: a visible mixed group selects
                                    // all of its rows, not just the ones matching the filter.
                                    for (group in visibleGroups) {
                                        for (item in group.items) {
                                            if (!selectedItemIds.contains(item.id)) {
                                                selectedItemIds.add(item.id)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    )
                    Text(
                        modifier = Modifier.weight(1f),
                        text =
                            stringResource(R.string.multiselect_item_count)
                                .format(
                                    selectedVideoCount,
                                    selectedAudioCount,
                                    selectedPictureCount,
                                ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            showRemoveMultipleItemsDialog = true
                        },
                        enabled = selectedItemIds.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(id = R.string.remove),
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = hostState) },
    ) { innerPadding ->
        if (fullVideoList.isEmpty())
            Box(modifier = Modifier.fillMaxSize()) {
                val painter =
                    rememberVectorPainter(image = DynamicColorImageVectors.videoSteaming())
                Column(
                    modifier = Modifier.align(Alignment.Center).widthIn(max = 360.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier =
                            Modifier.padding(vertical = 20.dp)
                                .fillMaxWidth(0.5f)
                                .widthIn(max = 240.dp),
                    )
                    Text(
                        text = stringResource(R.string.no_downloaded_media),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

        val cellCount =
            when (LocalWindowWidthState.current) {
                WindowWidthSizeClass.Expanded -> 2
                else -> 1
            }
        val span: (LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(cellCount) }
        LazyColumn(modifier = Modifier, state = lazyListState, contentPadding = innerPadding) {
            if (fullVideoList.isNotEmpty()) {
                item {
                    Column {
                        AnimatedVisibility(visible = viewState.isSearching) {
                            SealSearchBar(
                                modifier =
                                    Modifier.padding(horizontal = 12.dp).padding(vertical = 8.dp),
                                text = viewState.searchText,
                                placeholderText = stringResource(R.string.search_in_downloads),
                                onValueChange = viewModel::updateSearchText,
                            )
                        }
                        FilterChips(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    }
                }
            }
            taskQueueItems(
                tasks = taskStateMap.toList().sortedBy { it.second.downloadState },
                historyUrls = fullVideoList.map { DatabaseUtil.normalizeUrl(it.videoUrl) }.toSet(),
                onActionPost = postTaskAction,
                onMore = { task ->
                    view.slightHapticFeedback()
                    scope.launch {
                        selectedTask = task
                        delay(50)
                        taskSheetState.show()
                    }
                },
            )
            for (group in mediaGroups) {
                val info = group.cover

                item(key = group.key, contentType = { group.kind }) {
                    AnimatedVisibility(
                        modifier = Modifier,
                        visible = group.items.any { it.filterSort(viewState, filterSet) },
                        exit = shrinkVertically() + fadeOut(),
                        enter = expandVertically() + fadeIn(),
                    ) {
                        val toggleGroupSelection = {
                            val allSelected =
                                group.items.all { selectedItemIds.contains(it.id) }
                            if (allSelected) {
                                selectedItemIds.removeAll(group.items.map { it.id }.toSet())
                            } else {
                                group.items.forEach {
                                    if (!selectedItemIds.contains(it.id)) selectedItemIds.add(it.id)
                                }
                            }
                            Unit
                        }
                        val addToSelection = {
                            isSelectEnabled = true
                            group.items.forEach {
                                if (!selectedItemIds.contains(it.id)) selectedItemIds.add(it.id)
                            }
                            Unit
                        }
                        val showDetail = {
                            view.slightHapticFeedback()
                            currentVideoInfo = info
                            currentGroup = group
                            scope.launch {
                                showBottomSheet = true
                                delay(50)
                                sheetState.show()
                            }
                            Unit
                        }
                        if (isCardView) {
                            MediaHistoryCard(
                                title = info.displayTitle,
                                author = info.videoAuthor,
                                thumbnailUrl = info.thumbnailUrl,
                                videoPath = info.videoPath,
                                mediaKind = group.kind,
                                itemCount = group.itemCount,
                                videoFileSize =
                                    group.items.sumOf { fileSizeMap.getOrElse(it.id) { 0L } },
                                duration = durationMap[info.id],
                                onClick = { openMedia(group) },
                                onCopyLink = {
                                    clipboardManager.setText(AnnotatedString(info.videoUrl))
                                    ToastUtil.makeToastSuspend(
                                        App.context.getString(R.string.link_copied)
                                    )
                                },
                                onOpenSource = { uriHandler.openUri(info.videoUrl) },
                                onShare = {
                                    sharePaths(group.items.map { it.videoPath })
                                },
                                onDelete = {
                                    currentVideoInfo = info
                                    currentGroup = group
                                    showRemoveDialog = true
                                },
                                onLongClick = addToSelection,
                                onShowContextMenu = showDetail,
                                isSelectEnabled = { isSelectEnabled },
                                isSelected = {
                                    group.items.all { selectedItemIds.contains(it.id) }
                                },
                                onSelect = toggleGroupSelection,
                            )
                        } else
                            MediaCompactRow(
                                modifier = Modifier,
                                title = info.displayTitle,
                                author = info.videoAuthor,
                                thumbnailUrl = info.thumbnailUrl,
                                videoPath = info.videoPath,
                                mediaKind = group.kind,
                                itemCount = group.itemCount,
                                duration = durationMap[info.id],
                                isSelectEnabled = { isSelectEnabled },
                                isSelected = {
                                    group.items.all { selectedItemIds.contains(it.id) }
                                },
                                onSelect = toggleGroupSelection,
                                onClick = { openMedia(group) },
                                onLongClick = addToSelection,
                                onShowContextMenu = showDetail,
                            )
                    }
                }
            }
        }
    }

    if (showBottomSheet) {
        val isFileAvailable = fileSizeMap[currentVideoInfo.id] != 0L
        VideoDetailDrawer(
            sheetState = sheetState,
            info = currentVideoInfo,
            isFileAvailable = isFileAvailable,
            onDismissRequest = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { showBottomSheet = false }
            },
            onDelete = { showRemoveDialog = true },
            onOpenFile = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { showBottomSheet = false }
                val group =
                    currentGroup ?: MediaGroup("", listOf(currentVideoInfo))
                openMedia(group)
            },
            sharePaths = currentGroup?.items?.map { it.videoPath },
        )
    }

    TaskQueueSheet(
        task = selectedTask,
        state = selectedTask?.let { taskStateMap[it] },
        sheetState = taskSheetState,
        onDismissRequest = {
            scope.launch { taskSheetState.hide() }.invokeOnCompletion { selectedTask = null }
        },
        onActionPost = postTaskAction,
    )

    var deleteFile by remember { mutableStateOf(false) }

    if (showRemoveDialog) {
        RemoveItemDialog(
            info = currentVideoInfo,
            itemCount = currentGroup?.itemCount ?: 1,
            deleteFile = deleteFile,
            onDeleteFileToggled = { deleteFile = it },
            onRemoveConfirm = {
                viewModel.deleteDownloadHistory(
                    currentGroup?.items ?: listOf(currentVideoInfo),
                    deleteFile = deleteFile,
                )
            },
            onDismissRequest = { showRemoveDialog = false },
        )
    }

    if (showRemoveMultipleItemsDialog) {
        SealDialog(
            onDismissRequest = { showRemoveMultipleItemsDialog = false },
            icon = { Icon(Icons.Outlined.DeleteSweep, null) },
            title = { Text(stringResource(R.string.delete_info)) },
            text = {
                Column {
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        text =
                            stringResource(R.string.delete_multiple_items_msg)
                                .format(selectedItemIds.size),
                    )
                    CheckBoxItem(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        text =
                            stringResource(R.string.delete_file) +
                                " (${selectedFileSizeSum.toFileSizeText()})",
                        checked = deleteFile,
                    ) {
                        deleteFile = !deleteFile
                    }
                }
            },
            confirmButton = {
                ConfirmButton {
                    viewModel.deleteDownloadHistory(
                        infoList = videoList.filter { selectedItemIds.contains(it.id) },
                        deleteFile = deleteFile,
                    )
                    showRemoveMultipleItemsDialog = false
                    isSelectEnabled = false
                }
            },
            dismissButton = { DismissButton { showRemoveMultipleItemsDialog = false } },
        )
    }

    var backupString by remember { mutableStateOf("") }

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/plain")
        ) { uri ->
            uri?.let {
                scope.launch(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(backupString.toByteArray())
                    }
                    withContext(Dispatchers.Main) { showExportDialog = false }
                }
            }
        }

    if (showExportDialog) {
        val list =
            if (selectedItemIds.isNotEmpty()) {
                videoList.filter { selectedItemIds.contains(it.id) }
            } else {
                visibleGroups.flatMap { it.items }
            }

        ExportDialog(onDismissRequest = { showExportDialog = false }, itemCount = list.size) {
            type,
            destination ->
            list.backupToString(type).let {
                when (destination) {
                    Clipboard -> clipboardManager.setText(AnnotatedString(it))
                    File -> {
                        backupString = it
                        exportLauncher.launch(
                            BackupUtil.getDownloadHistoryExportFilename(context = context)
                        )
                    }
                }
                view.slightHapticFeedback()
                showExportDialog = false
            }
        }
    }

    val importLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                viewModel.importBackupFromUri(context, uri) {
                    viewModel.showImportedSnackbar(hostState, context, it)
                }
            }
        }

    if (showImportDialog) {

        ImportDialog(onDismissRequest = { showImportDialog = false }) { destination ->
            scope.launch {
                when (destination) {
                    Clipboard -> {
                        clipboardManager.getText()?.text?.let { str ->
                            viewModel.importBackupFromText(str) {
                                viewModel.showImportedSnackbar(hostState, context, it)
                            }
                        }
                    }

                    File -> {
                        importLauncher.launch("text/plain")
                    }
                }
            }
            view.slightHapticFeedback()
            showImportDialog = false
        }
    }
}

private fun List<DownloadedVideoInfo>.backupToString(type: BackupUtil.BackupType): String {
    return when (type) {
        BackupUtil.BackupType.DownloadHistory -> reversed().toJsonString()
        BackupUtil.BackupType.URLList -> toURLListString()
        else -> throw IllegalArgumentException()
    }
}
