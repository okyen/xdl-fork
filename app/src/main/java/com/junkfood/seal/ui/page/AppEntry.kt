package com.junkfood.seal.ui.page

import android.app.Activity
import android.net.Uri
import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalVideoPlayerLauncher
import com.junkfood.seal.ui.common.LocalMediaGalleryLauncher
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.animatedComposable
import com.junkfood.seal.ui.common.animatedComposableVariant
import com.junkfood.seal.ui.common.arg
import com.junkfood.seal.ui.common.id
import com.junkfood.seal.ui.common.slideInVerticallyComposable
import com.junkfood.seal.ui.page.command.TaskListPage
import com.junkfood.seal.ui.page.command.TaskLogPage
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.DownloadPageV2
import com.junkfood.seal.ui.page.player.PlayerPage
import com.junkfood.seal.ui.page.videolist.MediaGalleryPage
import com.junkfood.seal.ui.page.settings.SettingsPage
import com.junkfood.seal.ui.page.settings.about.AboutPage
import com.junkfood.seal.ui.page.settings.about.CreditsPage
import com.junkfood.seal.ui.page.settings.about.UpdatePage
import com.junkfood.seal.ui.page.settings.appearance.AppearancePreferences
import com.junkfood.seal.ui.page.settings.appearance.DarkThemePreferences
import com.junkfood.seal.ui.page.settings.appearance.LanguagePage
import com.junkfood.seal.ui.page.settings.command.TemplateEditPage
import com.junkfood.seal.ui.page.settings.command.TemplateListPage
import com.junkfood.seal.ui.page.settings.directory.DownloadDirectoryPreferences
import com.junkfood.seal.ui.page.settings.format.DownloadFormatPreferences
import com.junkfood.seal.ui.page.settings.format.SubtitlePreference
import com.junkfood.seal.ui.page.settings.general.GeneralDownloadPreferences
import com.junkfood.seal.ui.page.settings.interaction.InteractionPreferencePage
import com.junkfood.seal.ui.page.settings.network.CookieProfilePage
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.settings.network.NetworkPreferences
import com.junkfood.seal.ui.page.settings.network.WebViewPage
import com.junkfood.seal.ui.page.settings.troubleshooting.TroubleShootingPage
import com.junkfood.seal.ui.page.videolist.VideoListPage
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private const val TAG = "HomeEntry"

private val TopDestinations =
    listOf(Route.HOME, Route.TASK_LIST, Route.SETTINGS_PAGE, Route.DOWNLOADS)

@Composable
fun AppEntry(dialogViewModel: DownloadDialogViewModel) {

    val navController = rememberNavController()
    val context = LocalContext.current
    val view = LocalView.current
    val windowWidth = LocalWindowWidthState.current
    val sheetState by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val cookiesViewModel: CookiesViewModel = koinViewModel()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val versionReport = App.packageInfo.versionName.toString()
    val appName = stringResource(R.string.app_name)
    val scope = rememberCoroutineScope()


    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    val selectionState by dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    LaunchedEffect(sheetState, sheetValue, currentRoute) {
        if (
            sheetState is DownloadDialogViewModel.SheetState.Configure &&
                sheetValue == DownloadDialogViewModel.SheetValue.Expanded &&
                currentRoute != null &&
                currentRoute != Route.HOME
        ) {
            navController.popBackStack(route = Route.HOME, inclusive = false, saveState = true)
        }
    }

    var currentTopDestination by rememberSaveable { mutableStateOf(currentRoute) }

    LaunchedEffect(currentRoute) {
        if (currentRoute in TopDestinations) {
            currentTopDestination = currentRoute
        }
    }

    var lastBackAt by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = currentRoute == Route.HOME) {
        val now = System.currentTimeMillis()
        if (now - lastBackAt < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackAt = now
            context.makeToast(R.string.press_again_to_exit)
        }
    }

    // The navigation rail only exists for Expanded windows, so the bar owns compact+medium.
    val showBottomBar =
        windowWidth != WindowWidthSizeClass.Expanded &&
            (currentRoute == Route.HOME || currentRoute == Route.DOWNLOADS) &&
        sheetValue != DownloadDialogViewModel.SheetValue.Expanded
            && selectionState !is DownloadDialogViewModel.SelectionState.FormatSelection

    val navigateTop: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                launchSingleTop = true
                popUpTo(route = Route.HOME)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavigationDrawer(
            windowWidth = windowWidth,
            drawerState = drawerState,
            currentRoute = currentRoute,
            currentTopDestination = currentTopDestination,
            showQuickSettings = false,
            gesturesEnabled = false,
            onDismissRequest = { drawerState.close() },
            onNavigateToRoute = {
                if (currentRoute != it) {
                    navController.navigate(it) {
                        launchSingleTop = true
                        popUpTo(route = Route.HOME)
                    }
                }
            },
            footer = {
                Text(
                    appName + "\n" + versionReport,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            },
        ) {
            CompositionLocalProvider(
                LocalVideoPlayerLauncher provides
                    { path ->
                        navController.navigate("${Route.PLAYER}/${Uri.encode(path)}") {
                            launchSingleTop = true
                        }
                    },
                LocalMediaGalleryLauncher provides
                    { ids ->
                        if (ids.isNotEmpty()) {
                            navController.navigate(
                                "${Route.GALLERY}/${ids.joinToString(",")}"
                            ) {
                                launchSingleTop = true
                            }
                        }
                    },
            ) {
                NavHost(
                    // The app-level NavigationBar is drawn over the host, so a page with its own
                    // bottomBar (the history selection bar) would otherwise be hidden behind it.
                    modifier =
                        Modifier.align(Alignment.Center).padding(
                            bottom =
                                if (showBottomBar && currentRoute != Route.HOME) 84.dp else 0.dp,
                        ),
                    navController = navController,
                    startDestination = Route.HOME,
                ) {
                animatedComposable(Route.HOME) {
                    DownloadPageV2(
                        dialogViewModel = dialogViewModel,
                        bottomSpace = if (showBottomBar) 84.dp else 0.dp,
                        onNavigateTo = navigateTop,
                    )
                }
                animatedComposable(Route.DOWNLOADS) { VideoListPage() }
                animatedComposableVariant(Route.TASK_LIST) {
                    TaskListPage(
                        onNavigateBack = onNavigateBack,
                        onNavigateToDetail = { navController.navigate(Route.TASK_LOG id it) },
                    )
                }
                slideInVerticallyComposable(
                    Route.TASK_LOG arg Route.TASK_HASHCODE,
                    arguments = listOf(navArgument(Route.TASK_HASHCODE) { type = NavType.IntType }),
                ) {
                    TaskLogPage(
                        onNavigateBack = onNavigateBack,
                        taskHashCode = it.arguments?.getInt(Route.TASK_HASHCODE) ?: -1,
                    )
                }

                slideInVerticallyComposable(
                    Route.PLAYER arg Route.MEDIA_PATH,
                    arguments = listOf(navArgument(Route.MEDIA_PATH) { type = NavType.StringType }),
                ) {
                    PlayerPage(
                        path = it.arguments?.getString(Route.MEDIA_PATH).orEmpty(),
                        // Not the shared onNavigateBack: that one is gated on RESUMED, which is
                        // false while the fallback player app is already covering us.
                        onNavigateBack = {
                            if (
                                navController.currentDestination?.route ==
                                    Route.PLAYER arg Route.MEDIA_PATH
                            ) {
                                navController.popBackStack()
                            }
                        },
                    )
                }

                slideInVerticallyComposable(
                    Route.GALLERY arg Route.MEDIA_IDS,
                    arguments = listOf(navArgument(Route.MEDIA_IDS) { type = NavType.StringType }),
                ) {
                    val ids =
                        it.arguments
                            ?.getString(Route.MEDIA_IDS)
                            .orEmpty()
                            .split(',')
                            .mapNotNull { id -> id.toIntOrNull() }
                    MediaGalleryPage(
                        ids = ids,
                        onNavigateBack = {
                            if (
                                navController.currentDestination?.route ==
                                    Route.GALLERY arg Route.MEDIA_IDS
                            ) {
                                navController.popBackStack()
                            }
                        },
                    )
                }

                settingsGraph(
                    onNavigateBack = onNavigateBack,
                    onNavigateTo = { route ->
                        navController.navigate(route = route) { launchSingleTop = true }
                    },
                    cookiesViewModel = cookiesViewModel,
                )
            }
            }

            AppUpdater()
            YtdlpUpdater()
        }

        if (showBottomBar) {
            val downloader: DownloaderV2 = koinInject()
            val activeDownloads =
                downloader.getTaskStateMap().count { (_, state) ->
                    when (state.downloadState) {
                        is Task.DownloadState.Idle -> true
                        is Task.DownloadState.FetchingInfo -> true
                        is Task.DownloadState.ReadyWithInfo -> true
                        is Task.DownloadState.Running -> true
                        else -> false
                    }
                }
            BottomBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                currentRoute = currentRoute,
                onNavigate = navigateTop,
                activeDownloads = activeDownloads,
            )
        }
    }
}

@Composable
private fun BottomBar(
    modifier: Modifier = Modifier,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    activeDownloads: Int = 0,
) {
    NavigationBar(modifier = modifier) {
        // NavigationBarItem merges its descendants, which leaves the label TextView reporting
        // [0,0][0,0]; the description lands on the item node that actually owns the bounds.
        val homeLabel = stringResource(R.string.home)
        val downloadsLabel = stringResource(R.string.download)
        NavigationBarItem(
            modifier = Modifier.semantics { contentDescription = homeLabel },
            selected = currentRoute == Route.HOME,
            onClick = { onNavigate(Route.HOME) },
            icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
            label = { Text(homeLabel) },
        )
        NavigationBarItem(
            modifier = Modifier.semantics { contentDescription = downloadsLabel },
            selected = currentRoute == Route.DOWNLOADS,
            onClick = { onNavigate(Route.DOWNLOADS) },
            icon = {
                Box {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null)
                    if (activeDownloads > 0) {
                        Badge(
                            modifier =
                                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp),
                        ) {
                            Text(text = activeDownloads.toString())
                        }
                    }
                }
            },
            label = { Text(downloadsLabel) },
        )
    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit,
    cookiesViewModel: CookiesViewModel,
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        animatedComposable(Route.SETTINGS_PAGE) {
            SettingsPage(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(onNavigateBack = { onNavigateBack() }) {
                onNavigateTo(Route.TEMPLATE)
            }
        }
        animatedComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        animatedComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        animatedComposable(Route.ABOUT) {
            AboutPage(
                onNavigateBack = onNavigateBack,
                onNavigateToCreditsPage = { onNavigateTo(Route.CREDITS) },
                onNavigateToUpdatePage = { onNavigateTo(Route.AUTO_UPDATE) },
            )
        }
        animatedComposable(Route.CREDITS) { CreditsPage(onNavigateBack) }
        animatedComposable(Route.AUTO_UPDATE) { UpdatePage(onNavigateBack) }
        animatedComposable(Route.APPEARANCE) {
            AppearancePreferences(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        animatedComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences { onNavigateBack() }
        }
        animatedComposable(Route.TEMPLATE) {
            TemplateListPage(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.TEMPLATE_EDIT id it)
            }
        }
        animatedComposable(
            Route.TEMPLATE_EDIT arg Route.TEMPLATE_ID,
            arguments = listOf(navArgument(Route.TEMPLATE_ID) { type = NavType.IntType }),
        ) {
            TemplateEditPage(onNavigateBack, it.arguments?.getInt(Route.TEMPLATE_ID) ?: -1)
        }
        animatedComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        animatedComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(
                navigateToCookieProfilePage = { onNavigateTo(Route.COOKIE_PROFILE) }
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_PROFILE) {
            CookieProfilePage(
                cookiesViewModel = cookiesViewModel,
                navigateToCookieGeneratorPage = { onNavigateTo(Route.COOKIE_GENERATOR_WEBVIEW) },
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_GENERATOR_WEBVIEW) {
            WebViewPage(cookiesViewModel = cookiesViewModel) {
                onNavigateBack()
                CookieManager.getInstance().flush()
            }
        }
        animatedComposable(Route.TROUBLESHOOTING) {
            TroubleShootingPage(onNavigateTo = onNavigateTo, onBack = onNavigateBack)
        }
    }
}
