package com.junkfood.seal.ui.page.downloadv2

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.junkfood.seal.App
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.page.WelcomeDialog
import com.junkfood.seal.util.CLIPBOARD_MONITOR
import com.junkfood.seal.util.DarkThemePreference
import com.junkfood.seal.util.FormatCache
import com.junkfood.seal.util.hasDownloadableMedia
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import android.content.res.Configuration
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalFixedColorRoles
import com.junkfood.seal.ui.common.LocalVideoPlayerLauncher
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SelectionGroupDefaults
import com.junkfood.seal.ui.component.SelectionGroupItem
import com.junkfood.seal.ui.component.SelectionGroupRow
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.PreferencesMock
import com.junkfood.seal.ui.svg.DynamicColorImageVectors
import com.junkfood.seal.ui.svg.drawablevectors.download
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.io.File

private const val TAG = "DownloadPageV2"

private const val FORK_REPO_URL = "https://github.com/okyen/xdl-fork"

sealed interface UiAction {
    data class OpenFile(val filePath: String?) : UiAction

    data class ShareFile(val filePath: String?) : UiAction

    data class OpenThumbnailURL(val url: String) : UiAction

    data object CopyVideoURL : UiAction

    data class OpenVideoURL(val url: String) : UiAction

    data object Cancel : UiAction

    data object Delete : UiAction

    data object Resume : UiAction

    data class CopyErrorReport(val throwable: Throwable) : UiAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadPageV2(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit = {},
    bottomSpace: Dp = 0.dp,
    dialogViewModel: DownloadDialogViewModel,
    downloader: DownloaderV2 = koinInject(),
) {
    val view = LocalView.current
    LaunchedEffect(Unit) {
        // The reference app comes back to the quality panel you left open; we only do so when
        // it was dismissed-by-nothing, since FormatCache is cleared on close.
        val cached = withContext(Dispatchers.IO) { FormatCache.load() }
        if (cached != null && cached.hasDownloadableMedia) {
            dialogViewModel.postAction(Action.RestoreFormats(cached))
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    val lifecycleOwner = LocalLifecycleOwner.current
    val systemClipboard = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    var lastClippedUrl by rememberSaveable { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && CLIPBOARD_MONITOR.getBoolean()) {
                val clip = systemClipboard.primaryClip
                val text =
                    clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
                        .orEmpty()
                if (
                    text.startsWith("http") &&
                        text != lastClippedUrl &&
                        dialogViewModel.sheetValueFlow.value !=
                        DownloadDialogViewModel.SheetValue.Expanded &&
                        dialogViewModel.sheetStateFlow.value is
                        DownloadDialogViewModel.SheetState.InputUrl &&
                        dialogViewModel.selectionStateFlow.value is
                        DownloadDialogViewModel.SelectionState.Idle
                ) {
                    lastClippedUrl = text
                    // Same destination as the paste button: the quality panel, not the sheet.
                    dialogViewModel.postAction(
                        Action.FetchFormats(
                            url = text,
                            audioOnly = false,
                            preferences = DownloadUtil.DownloadPreferences.createFromPreferences(),
                        )
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DownloadPageImplV2(
        modifier = modifier,
        bottomSpace = bottomSpace,
        downloadCallback = {
            view.slightHapticFeedback()
            dialogViewModel.postAction(Action.ShowSheet())
        },
        onQuickFetch = { url ->
            view.slightHapticFeedback()
            // 检查网址 goes straight to the quality panel; the settings sheet lives in the
            // home overflow now.
            dialogViewModel.postAction(
                Action.FetchFormats(
                    url = url,
                    audioOnly = false,
                    preferences = DownloadUtil.DownloadPreferences.createFromPreferences(),
                )
            )
        },
        onNavigateTo = onNavigateTo,
    )

    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    val state by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()

    val selectionState = dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle().value

    var showDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(sheetValue) {
        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
            showDialog = true
        } else {
            launch { sheetState.hide() }.invokeOnCompletion { showDialog = false }
        }
    }

    if (showDialog) {

        DownloadDialog(
            state = state,
            sheetState = sheetState,
            config = Config(),
            preferences = preferences,
            onPreferencesUpdate = { preferences = it },
            onActionPost = { dialogViewModel.postAction(it) },
        )
    }
    when (selectionState) {
        is DownloadDialogViewModel.SelectionState.FormatSelection ->
            FormatPage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )

        is DownloadDialogViewModel.SelectionState.PlaylistSelection -> {
            PlaylistSelectionPage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )
        }

        DownloadDialogViewModel.SelectionState.Idle -> {}
    }
}

@Composable
private operator fun PaddingValues.plus(other: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        top = calculateTopPadding() + other.calculateTopPadding(),
        bottom = calculateBottomPadding() + other.calculateBottomPadding(),
        start =
            calculateStartPadding(layoutDirection) + other.calculateStartPadding(layoutDirection),
        end = calculateEndPadding(layoutDirection) + other.calculateEndPadding(layoutDirection),
    )
}

private const val HeaderSpacingDp = 28

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadPageImplV2(
    modifier: Modifier = Modifier,
    bottomSpace: Dp = 0.dp,
    downloadCallback: () -> Unit = {},
    onQuickFetch: (String) -> Unit = {},
    onNavigateTo: (String) -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { windowInsetsPadding ->
        val windowWidthSizeClass = LocalWindowWidthState.current
        val spacerHeight =
            with(LocalDensity.current) {
                if (windowWidthSizeClass != WindowWidthSizeClass.Compact) 0f
                else HeaderSpacingDp.dp.toPx()
            }
        var headerOffset by remember { mutableFloatStateOf(spacerHeight) }

        Column(
            modifier =
                Modifier.fillMaxSize()
                    .then(
                        if (windowWidthSizeClass != WindowWidthSizeClass.Compact) Modifier
                        else
                            Modifier.nestedScroll(
                                connection =
                                    TopBarNestedScrollConnection(
                                        maxOffset = spacerHeight,
                                        flingAnimationSpec = rememberSplineBasedDecay(),
                                        offset = { headerOffset },
                                        onOffsetUpdate = { headerOffset = it },
                                    )
                            )
                    )
        ) {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(with(LocalDensity.current) { headerOffset.toDp() }))
                    Header(
                        onNavigateTo = onNavigateTo,
                        downloadCallback = downloadCallback,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (headerOffset <= 0.1f && spacerHeight > 0f) {
                        HorizontalDivider(thickness = Dp.Hairline)
                    }
                }

                val downloader: DownloaderV2 = koinInject()
                val queueMap = downloader.getTaskStateMap()
                // The queue map has no reliable order, so pick what the card is actually for:
                // whatever is running now, otherwise the newest finished file.
                val latestState = run {
                    val entries = queueMap.entries.toList()
                    val active =
                        entries.firstOrNull { (_, st) ->
                            when (st.downloadState) {
                                is Task.DownloadState.Idle -> true
                                is Task.DownloadState.FetchingInfo -> true
                                is Task.DownloadState.ReadyWithInfo -> true
                                is Task.DownloadState.Running -> true
                                else -> false
                            }
                        }
                    fun completedPath(entry: Map.Entry<Task, Task.State>): String? =
                        (entry.value.downloadState as? Task.DownloadState.Completed)?.filePath
                    val newestDone =
                        entries
                            .filter { completedPath(it)?.let { p -> File(p).exists() } == true }
                            .maxByOrNull { File(completedPath(it) ?: "").lastModified() }
                    (active ?: newestDone ?: entries.lastOrNull())?.value
                }
                val playVideo = LocalVideoPlayerLauncher.current

                Column(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(windowInsetsPadding)
                            .padding(horizontal = 13.dp)
                            .padding(bottom = 24.dp + bottomSpace),
                ) {
                    PasteField(onQuickFetch = onQuickFetch)

                    if (latestState != null) {
                        Spacer(Modifier.height(14.dp))
                        HomeTaskCard(
                            viewState = latestState.viewState,
                            downloadState = latestState.downloadState,
                            onClick = {
                                val path =
                                    (latestState.downloadState as? Task.DownloadState.Completed)?.filePath
                                if (path != null) {
                                    playVideo(path)
                                } else {
                                    onNavigateTo(Route.DOWNLOADS)
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text =
                                stringResource(
                                    R.string.save_path_hint,
                                    App.videoDownloadDir.removePrefix("/storage/emulated/0")
                                        .ifEmpty { App.videoDownloadDir },
                                ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Header(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit = {},
    downloadCallback: () -> Unit = {},
) {
    val windowWidthSizeClass = LocalWindowWidthState.current
    when (windowWidthSizeClass) {
        WindowWidthSizeClass.Expanded -> {
            HeaderExpanded(
                modifier = modifier,
                onNavigateTo = onNavigateTo,
                downloadCallback = downloadCallback,
            )
        }
        else -> {
            HeaderCompact(
                modifier = modifier,
                onNavigateTo = onNavigateTo,
                downloadCallback = downloadCallback,
            )
        }
    }
}

@Composable
private fun HeaderCompact(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit = {},
    downloadCallback: () -> Unit = {},
) {

    Row(modifier = modifier.height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name),
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
        )
        Spacer(modifier = Modifier.weight(1f))
        OpenXButton()
        HomeOverflow(
            onNavigateTo = onNavigateTo,
            downloadCallback = downloadCallback,
        )
    }
}

@Composable
private fun HeaderExpanded(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit = {},
    downloadCallback: () -> Unit = {},
) {
    Row(modifier = modifier.height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
        )
        Spacer(modifier = Modifier.weight(1f))
        OpenXButton()
        HomeOverflow(
            onNavigateTo = onNavigateTo,
            downloadCallback = downloadCallback,
        )
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun PasteField(onQuickFetch: (String) -> Unit = {}) {
    val context = LocalContext.current
    val clipboard = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    var text by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Reference: a filled rounded box with a placeholder, no outline and no floating label.
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.paste_url_hint)) },
            shape = RoundedCornerShape(10.dp),
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                enabled = text.isNotBlank(),
                onClick = { if (text.isNotBlank()) onQuickFetch(text.trim()) },
            ) {
                Text(stringResource(R.string.check_url))
            }
            Spacer(Modifier.width(14.dp))
            Button(
                onClick = {
                    val clip =
                        clipboard?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.text
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                    if (clip.isNotEmpty()) {
                        text = clip
                        onQuickFetch(clip)
                    } else {
                        context.makeToast(R.string.paste_fail_msg)
                    }
                },
            ) {
                Text(stringResource(R.string.paste))
            }
        }
    }
}internal class DownloadPageV2Test {
    private val mockDownloader =
        object : DownloaderV2 {
            private val map = mutableStateMapOf<Task, Task.State>()

            init {
                val viewState =
                    Task.ViewState(title = "Sample title", uploader = "dummy video uploader")
                val list =
                    listOf(
                        Task.State(Idle, null, viewState),
                        Task.State(Canceled(Task.RestartableAction.Download), null, viewState),
                        Task.State(Completed(null), null, viewState),
                    )
                map.run {
                    repeat(9) {
                        put(Task(url = "$it", preferences = PreferencesMock), list[it % 3])
                    }
                }
                val scope = CoroutineScope(SupervisorJob())

                scope.launch(Dispatchers.Default) {
                    while (true) {
                        delay(1000)
                        val newEntries =
                            map.toMap().map { (task, state) ->
                                val newDownloadState =
                                    when (state.downloadState) {
                                        is Canceled -> Idle
                                        is Completed -> Idle
                                        is Error -> Idle
                                        is FetchingInfo -> ReadyWithInfo
                                        Idle -> FetchingInfo(Job(), task.id)
                                        ReadyWithInfo -> Running(Job(), task.id)
                                        is Running -> {
                                            val preState: Running = state.downloadState
                                            if (preState.progress >= 1f) Completed(null)
                                            else preState.copy(progress = preState.progress + 0.1f)
                                        }
                                    }
                                task to state.copy(downloadState = newDownloadState)
                            }
                        Snapshot.withMutableSnapshot {
                            newEntries.forEach { (task, state) ->
                                delay(100)
                                map[task] = state
                            }
                        }
                    }
                }
            }

            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
                return map
            }

            override fun cancel(task: Task): Boolean {
                return false
            }

            override fun restart(task: Task) {}

            override fun enqueue(task: Task) {}

            override fun enqueue(task: Task, state: Task.State) {}

            override fun remove(task: Task): Boolean {
                return true
            }
        }

    @Composable
    @Preview(name = "Light", uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Preview(name = "Tablet", device = "spec:width=600dp,height=800dp,dpi=240")
    private fun Preview() {

        val downloader: DownloaderV2 = mockDownloader
        SealTheme {
            Column() {
                DownloadPageImplV2(

                    onNavigateTo = {},
                )
            }
        }
    }
}

private const val TWITTER_PACKAGE = "com.twitter.android"

/**
 * The reference downloader puts a bird icon on its home bar that jumps straight into X, so
 * you can share a post back into the app instead of hunting for a link. Falls back to the
 * website when the app is not installed.
 */
@Composable
private fun OpenXButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(
        modifier =
            modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable {
                    val intent =
                        context.packageManager.getLaunchIntentForPackage(TWITTER_PACKAGE)
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://x.com"))
                    runCatching { context.startActivity(intent) }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_x_mark),
            contentDescription = stringResource(R.string.open_x),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * The reference app keeps dark mode and exit one tap away in the home bar; ours hid both
 * behind the drawer.
 */
@Composable
private fun HomeOverflow(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit = {},
    downloadCallback: () -> Unit = {},
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var showHowTo by remember { mutableStateOf(false) }
    val darkValue = PreferenceUtil.AppSettingsStateFlow.value.darkTheme.darkThemeValue
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.show_more_actions),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            // Reference app order for the five entries it has; the three we keep on top of it
            // (guide / troubleshooting / custom command) follow, nothing is dropped.
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_before_download)) },
                leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                onClick = {
                    expanded = false
                    downloadCallback()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_app)) },
                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                onClick = {
                    expanded = false
                    context.startActivity(
                        Intent.createChooser(
                            Intent().apply {
                                action = Intent.ACTION_SEND
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, FORK_REPO_URL)
                            },
                            context.getString(R.string.share_app),
                        )
                    )
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.exit)) },
                leadingIcon = { Icon(Icons.Outlined.Close, null) },
                onClick = {
                    expanded = false
                    (context as? Activity)?.finish()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings)) },
                leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                onClick = {
                    expanded = false
                    onNavigateTo(Route.SETTINGS_PAGE)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.dark_theme)) },
                leadingIcon = { Icon(Icons.Outlined.DarkMode, null) },
                trailingIcon = {
                    Text(
                        text =
                            stringResource(
                                if (darkValue == DarkThemePreference.ON) R.string.on
                                else R.string.off,
                            ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                onClick = {
                    PreferenceUtil.modifyDarkThemePreference(
                        darkThemeValue =
                            if (darkValue == DarkThemePreference.ON) DarkThemePreference.OFF
                            else DarkThemePreference.ON,
                    )
                    expanded = false
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.user_guide)) },
                leadingIcon = { Icon(Icons.Outlined.HelpOutline, null) },
                onClick = {
                    expanded = false
                    showHowTo = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.trouble_shooting)) },
                leadingIcon = { Icon(Icons.Outlined.Build, null) },
                onClick = {
                    expanded = false
                    onNavigateTo(Route.TROUBLESHOOTING)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.custom_command)) },
                leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                onClick = {
                    expanded = false
                    onNavigateTo(Route.TASK_LIST)
                },
            )
        }
    }
    WelcomeDialog(
        onClick = { onNavigateTo(Route.SETTINGS_PAGE) },
        show = showHowTo,
        onManualDismiss = { showHowTo = false },
    )
}
