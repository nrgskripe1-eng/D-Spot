package com.mika.dspot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import com.mika.common.LibraryChipType
import com.mika.domain.data.player.GenericMediaItem
import com.mika.domain.manager.DataStoreManager
import com.mika.domain.manager.DataStoreManager.Values.TRUE
import kotlinx.coroutines.launch
import com.mika.dspot.ui.navigation.destination.home.ChangelogDestination
import com.mika.dspot.ui.screen.other.ChangelogEntry
import com.mika.dspot.ui.screen.other.WhatsNewDialog
import com.mika.dspot.ui.screen.other.loadChangelogEntries
import com.mika.logger.Logger
import com.mika.dspot.expect.Orientation
import com.mika.dspot.expect.currentOrientation
import com.mika.dspot.expect.openUrl
import com.mika.dspot.expect.startInAppUpdate
import com.mika.dspot.expect.installDownloadedUpdate
import com.mika.dspot.expect.getDownloadedUpdatePath
import com.mika.dspot.expect.cleanupDownloadedUpdates
import com.mika.dspot.expect.getInstalledAppVersionName
import com.mika.dspot.expect.UpdateDownloadState
import com.mika.dspot.expect.ui.layerBackdrop
import com.mika.dspot.expect.ui.rememberBackdrop
import com.mika.dspot.extension.copy
import com.mika.dspot.ui.component.AppBottomNavigationBar
import com.mika.dspot.ui.component.AppNavigationRail
import com.mika.dspot.ui.component.DesktopTopNavigationBar
import com.mika.dspot.ui.component.LiquidGlassAppBottomNavigationBar
import com.mika.dspot.ui.component.LocalAppDialogOpen
import com.mika.dspot.ui.component.LocalNavController
import com.mika.dspot.ui.component.LocalNowPlayingOpen
import com.mika.dspot.ui.component.LocalUserStarted
import com.mika.dspot.ui.icon.ArrowForwardIos
import com.mika.dspot.ui.icon.SimpIcons
import com.mika.dspot.ui.navigation.destination.home.AnalyticsDestination
import com.mika.dspot.ui.navigation.destination.home.HomeDestination
import com.mika.dspot.ui.navigation.destination.home.NotificationDestination
import com.mika.dspot.ui.navigation.destination.search.SearchDestination
import com.mika.dspot.ui.navigation.destination.home.WrappedDestination
import com.mika.dspot.ui.navigation.destination.library.LibraryDestination
import com.mika.dspot.ui.navigation.destination.library.LibraryDynamicPlaylistDestination
import com.mika.dspot.ui.navigation.destination.library.MixForYouDestination
import com.mika.dspot.ui.navigation.destination.list.AlbumDestination
import com.mika.dspot.ui.navigation.destination.list.ArtistDestination
import com.mika.dspot.ui.navigation.destination.list.PlaylistDestination
import com.mika.dspot.ui.navigation.destination.player.FullscreenDestination
import com.mika.dspot.ui.navigation.graph.AppNavigationGraph
import com.mika.dspot.ui.screen.MiniPlayer
import com.mika.dspot.ui.screen.other.UnofficialBuildScreen
import com.mika.dspot.ui.screen.player.NowPlayingScreen
import com.mika.dspot.ui.screen.player.NowPlayingScreenContent
import com.mika.dspot.ui.theme.AppTheme
import com.mika.dspot.ui.theme.ForceDarkContent
import com.mika.dspot.ui.theme.desktopPanelDark
import com.mika.dspot.ui.theme.desktopWindowDark
import com.mika.dspot.ui.theme.desktopWindowLight
import com.mika.dspot.ui.theme.fontFamily
import com.mika.dspot.ui.theme.parseThemeColorHex
import com.mika.dspot.ui.theme.typo
import com.mika.dspot.utils.VersionManager
import com.mika.dspot.utils.isAppLinkAvailable
import com.mika.dspot.utils.libraryTabOf
import com.mika.dspot.viewModel.SharedViewModel
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import dspot.composeapp.generated.resources.Res
import dspot.composeapp.generated.resources.cancel
import dspot.composeapp.generated.resources.do_not_show_again
import dspot.composeapp.generated.resources.download
import dspot.composeapp.generated.resources.downloading
import dspot.composeapp.generated.resources.good_night
import dspot.composeapp.generated.resources.no_update
import dspot.composeapp.generated.resources.notification
import dspot.composeapp.generated.resources.settings
import dspot.composeapp.generated.resources.sleep_timer_off
import dspot.composeapp.generated.resources.this_app_needs_to_access_your_notification
import dspot.composeapp.generated.resources.this_link_is_not_supported
import dspot.composeapp.generated.resources.unknown
import dspot.composeapp.generated.resources.update_available
import dspot.composeapp.generated.resources.update_message
import dspot.composeapp.generated.resources.yes
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class, ExperimentalFoundationApi::class)
@Composable
fun App(
    viewModel: SharedViewModel = koinInject(),
    showDesktopNotificationPermissionDialog: Boolean = false,
    onDismissDesktopNotificationPermissionDialog: (doNotShowAgain: Boolean) -> Unit = {},
    onOpenDesktopNotificationSettings: (doNotShowAgain: Boolean) -> Unit = {},
) {
    val windowSize = currentWindowAdaptiveInfo().windowSizeClass
    val navController = rememberNavController()
    val isDesktopShell = getPlatform() == Platform.Desktop

    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val nowPlayingData by viewModel.nowPlayingState.collectAsStateWithLifecycle()
    val nowPlayingScreenData by viewModel.nowPlayingScreenData.collectAsStateWithLifecycle()
    val updateData by viewModel.updateResponse.collectAsStateWithLifecycle()
    val intent by viewModel.intent.collectAsStateWithLifecycle()
    val showNotificationPermissionDialog by viewModel.showNotificationPermissionDialog.collectAsStateWithLifecycle()

    val isLiquidGlassEnabled by viewModel.getEnableLiquidGlass().collectAsStateWithLifecycle(DataStoreManager.FALSE)
    // Analytics only makes sense with local tracking on, so its tab follows that setting.
    val isLocalTrackingEnabled by viewModel.getLocalTrackingEnabled().collectAsStateWithLifecycle(DataStoreManager.FALSE)
    val showAnalyticsTab = isLocalTrackingEnabled == TRUE
    // Mix for you comes from the signed-in YouTube account, so its tab follows the session — the
    // same condition that used to hide the chip inside Library.
    val isYouTubeLoggedIn by viewModel.getYouTubeLoggedIn().collectAsStateWithLifecycle(DataStoreManager.FALSE)
    val showMixForYouTab = isYouTubeLoggedIn == TRUE

    val themeMode by viewModel.getThemeMode().collectAsStateWithLifecycle(DataStoreManager.THEME_MODE_DARK)
    val themeColorSource by viewModel.getThemeColorSource().collectAsStateWithLifecycle(DataStoreManager.THEME_COLOR_DEFAULT)
    val customThemeColorHex by viewModel.getCustomThemeColor().collectAsStateWithLifecycle(DataStoreManager.DEFAULT_THEME_COLOR_HEX)
    val isOfficialBuild by viewModel.isOfficialBuild.collectAsStateWithLifecycle()
    // MiniPlayer visibility: derived, never stored.
    //
    // This used to be a rememberSaveable Boolean written by a LaunchedEffect. Two things went
    // wrong with that. The effect only runs AFTER the first composition, so the first frame drew
    // whatever the initial value said — and rememberSaveable RESTORES a previously saved value,
    // so flipping that initial value from true to false changed nothing on a process that had
    // already saved true. The bar therefore showed, hid, and showed again on every start.
    //
    // Reading it straight from nowPlayingData removes both failure modes: there is no first-frame
    // guess to be wrong, and no saved copy to disagree with the source.
    val isShowMiniPlayer by remember {
        derivedStateOf {
            val item = nowPlayingData?.mediaItem
            item != null && item != GenericMediaItem.EMPTY
        }
    }

    // Now playing screen
    var isShowNowPlaylistScreen by rememberSaveable {
        mutableStateOf(false)
    }

    // Fullscreen
    var isInFullscreen by rememberSaveable {
        mutableStateOf(false)
    }

    var isNavBarVisible by rememberSaveable {
        mutableStateOf(true)
    }

    var shouldShowUpdateDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var whatsNewEntry by remember { mutableStateOf<ChangelogEntry?>(null) }
    val whatsNewScope = androidx.compose.runtime.rememberCoroutineScope()
    val appDataStoreManager: DataStoreManager = org.koin.compose.koinInject()
    var installedAppVersionName by remember {
        mutableStateOf(getInstalledAppVersionName() ?: VersionManager.getVersionName())
    }
    var updateDownloadState by remember { mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle) }

    // Every dialog this file raises on its own. Home's launch banner waits until none is up; see
    // LocalAppDialogOpen. (The banner waits for a running update check by itself.)
    val appDialogOpen =
        shouldShowUpdateDialog || whatsNewEntry != null || showNotificationPermissionDialog ||
            showDesktopNotificationPermissionDialog || sleepTimerState.isDone

    // Set by the first press or wheel scroll anywhere in the app this launch, or by opening Now
    // Playing. A launch banner that has not had its turn yet then waits for a later launch.
    var userStarted by remember {
        mutableStateOf(false)
    }
    LaunchedEffect(isShowNowPlaylistScreen) {
        if (isShowNowPlaylistScreen) userStarted = true
    }

    val hazeState =
        rememberHazeState()

    LaunchedEffect(intent) {
        val intent = intent ?: return@LaunchedEffect
        val data = intent.data
        Logger.d("MainActivity", "onCreate: $data")
        if (data != null) {
            if (data.scheme == "dspot" && data.host == "notification") {
                viewModel.setIntent(null)
                navController.navigate(
                    NotificationDestination,
                )
            } else if (data.scheme == "wordbyword" && data.host == "lastfm-auth") {
                // Last.fm sends the user back here after they approve access, carrying the request
                // token: wordbyword://lastfm-auth?token=xxx. The callback is fixed on the API
                // account, which is why the scheme is not "dspot".
                val token = data.getQueryParameter("token")
                Logger.d("MainActivity", "Last.fm callback, token present: ${!token.isNullOrEmpty()}")
                viewModel.setIntent(null)
                // Deliberately no navigation: the login screen is almost certainly already open —
                // the browser was opened from it — and navigating would stack a second copy on top
                // of it. The token is handed straight to the shared view model, and the screen
                // closes itself when it sees a session key appear.
                token?.let { viewModel.completeLastfmLogin(it) }
            } else if (data.host == "dspot.app" || data.scheme == "dspot") {
                // https://dspot.app/app/watch?v=VIDEO_ID
                // https://dspot.app/app/playlist?list=PLAYLIST_ID
                // https://dspot.app/app/channel/CHANNEL_ID
                // dspot://watch?v=VIDEO_ID  (host="watch", no path)
                // dspot://playlist?list=PLAYLIST_ID
                // dspot://channel/CHANNEL_ID
                val segments = data.pathSegments
                // For dspot.app: segments = ["app", "watch"] → appPath = segments[1]
                // For dspot://: host IS the appPath (e.g. host="watch"), segments = []
                val appPath =
                    if (data.scheme == "dspot") {
                        data.host
                    } else {
                        segments.getOrNull(1)
                    }
                Logger.d("MainActivity", "dspot.app deep link, appPath: $appPath")
                // A path added to the when below must also go into APP_LINK_PATHS in AppLinks.kt.
                // Some screens exist only with local tracking on or while signed in to YouTube; see
                // isAppLinkAvailable. Read before setIntent(null): clearing the intent changes this
                // effect's key, and the next frame cancels the effect wherever it is suspended, which
                // would lose a navigation waiting on these reads.
                val localTrackingOn = viewModel.getLocalTrackingEnabled().first() == TRUE
                val youTubeLoggedIn = viewModel.getYouTubeLoggedIn().first() == TRUE
                viewModel.setIntent(null)
                when (appPath) {
                    "watch" -> {
                        data.getQueryParameter("v")?.let { videoId ->
                            viewModel.loadSharedMediaItem(videoId)
                        }
                    }

                    "search" -> {
                        navController.navigate(SearchDestination)
                    }

                    "soundcloud" -> {
                        data.getQueryParameter("url")?.let { scUrl ->
                            viewModel.resolveSoundCloudLink(
                                url = scUrl,
                                onNavigatePlaylist = { playlistId ->
                                    navController.navigate(PlaylistDestination(playlistId = playlistId))
                                },
                                onNavigateArtist = { channelId ->
                                    navController.navigate(ArtistDestination(channelId = channelId))
                                },
                            )
                        }
                    }

                    "spotify" -> {
                        val type = data.getQueryParameter("type")
                        val id = data.getQueryParameter("id")
                        if (!type.isNullOrBlank() && !id.isNullOrBlank()) {
                            when (type) {
                                "playlist" -> navController.navigate(PlaylistDestination(playlistId = "sp_pl_$id"))
                                "album" -> navController.navigate(PlaylistDestination(playlistId = "sp_al_$id"))
                                "user" -> navController.navigate(ArtistDestination(channelId = "sp_user_$id"))
                                else -> viewModel.resolveSpotifyLink(
                                    type = type,
                                    id = id,
                                    onNavigateArtist = { channelId ->
                                        navController.navigate(ArtistDestination(channelId = channelId))
                                    },
                                    onNavigateAlbum = { browseId ->
                                        navController.navigate(AlbumDestination(browseId = browseId))
                                    },
                                    onNavigatePlaylist = { playlistId ->
                                        navController.navigate(PlaylistDestination(playlistId = playlistId))
                                    },
                                    onNavigateSearch = { _ ->
                                        navController.navigate(SearchDestination)
                                    },
                                )
                            }
                        }
                    }

                    "playlist" -> {
                        data.getQueryParameter("list")?.let { playlistId ->
                            if (playlistId.startsWith("OLAK5uy_")) {
                                navController.navigate(AlbumDestination(browseId = playlistId))
                            } else if (playlistId.startsWith("VL")) {
                                navController.navigate(PlaylistDestination(playlistId = playlistId))
                            } else {
                                navController.navigate(PlaylistDestination(playlistId = "VL$playlistId"))
                            }
                        }
                    }

                    "channel", "c" -> {
                        // dspot://channel/UCxxx → segments = ["UCxxx"]
                        // dspot.app/app/channel/UCxxx → segments = ["app", "channel", "UCxxx"]
                        val artistId =
                            if (data.scheme == "dspot") {
                                segments.firstOrNull()
                            } else {
                                segments.getOrNull(2)
                            }
                        artistId?.let {
                            if (it.startsWith("UC")) {
                                navController.navigate(ArtistDestination(channelId = it))
                            } else {
                                viewModel.makeToast(getString(Res.string.this_link_is_not_supported))
                            }
                        }
                    }

                    "album" -> {
                        data.getQueryParameter("id")?.let { albumId ->
                            navController.navigate(AlbumDestination(browseId = albumId))
                        }
                    }

                    // dspot://library                     → the Library tab
                    // dspot://library?type=favorite       → one of its collections
                    // Added for the Playlists widget, whose shortcuts have to reach these
                    // screens from the home screen without the app already running.
                    "library" -> {
                        val type = data.getQueryParameter("type")
                        if (type.isNullOrBlank()) {
                            // dspot://library?tab=wrapped → the Library tab on one of its chips,
                            // named as LibraryChipType stores them (a launch banner points at Wrapped).
                            val tab = libraryTabOf(data)
                            if (!isAppLinkAvailable(appPath, tab, localTrackingOn, youTubeLoggedIn)) {
                                viewModel.makeToast(getString(Res.string.this_link_is_not_supported))
                            } else {
                                viewModel.requestLibraryTab(tab)
                                navController.navigate(LibraryDestination)
                            }
                        } else {
                            navController.navigate(LibraryDynamicPlaylistDestination(type = type))
                        }
                    }

                    // dspot://analytics — added for the launch banners.
                    "analytics" -> {
                        if (isAppLinkAvailable(appPath, null, localTrackingOn, youTubeLoggedIn)) {
                            navController.navigate(AnalyticsDestination)
                        } else {
                            viewModel.makeToast(getString(Res.string.this_link_is_not_supported))
                        }
                    }

                    // dspot://taste — the AI taste card, which sits on Your library. A link of its
                    // own rather than library?tab=your_library, so it can say that the card exists only
                    // while local tracking is on.
                    "taste" -> {
                        if (isAppLinkAvailable(appPath, null, localTrackingOn, youTubeLoggedIn)) {
                            viewModel.requestLibraryTab(LibraryChipType.YOUR_LIBRARY)
                            navController.navigate(LibraryDestination)
                        } else {
                            viewModel.makeToast(getString(Res.string.this_link_is_not_supported))
                        }
                    }

                    else -> {
                        viewModel.makeToast(getString(Res.string.this_link_is_not_supported))
                    }
                }
            } else {
                Logger.d("MainActivity", "onCreate: $data")
                when (val path = data.pathSegments.firstOrNull()) {
                    "playlist" -> {
                        data
                            .getQueryParameter("list")
                            ?.let { playlistId ->
                                viewModel.setIntent(null)
                                if (playlistId.startsWith("OLAK5uy_")) {
                                    navController.navigate(
                                        AlbumDestination(
                                            browseId = playlistId,
                                        ),
                                    )
                                } else if (playlistId.startsWith("VL")) {
                                    navController.navigate(
                                        PlaylistDestination(
                                            playlistId = playlistId,
                                        ),
                                    )
                                } else {
                                    navController.navigate(
                                        PlaylistDestination(
                                            playlistId = "VL$playlistId",
                                        ),
                                    )
                                }
                            }
                    }

                    "channel", "c" -> {
                        data.lastPathSegment?.let { artistId ->
                            if (artistId.startsWith("UC")) {
                                viewModel.setIntent(null)
                                navController.navigate(
                                    ArtistDestination(
                                        channelId = artistId,
                                    ),
                                )
                            } else {
                                viewModel.makeToast(
                                    getString(
                                        Res.string.this_link_is_not_supported,
                                    ),
                                )
                            }
                        }
                    }

                    else -> {
                        when {
                            path == "watch" -> data.getQueryParameter("v")
                            data.host == "youtu.be" -> path
                            else -> null
                        }?.let { videoId ->
                            viewModel.loadSharedMediaItem(videoId)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(updateData, installedAppVersionName) {
        val response = updateData ?: return@LaunchedEffect
        if (VersionManager.isBehind(installedAppVersionName, response.tagName)) {
            if (viewModel.showedUpdateDialog) shouldShowUpdateDialog = true
        } else {
            // Android can restore the old dialog after the package installer returns. Reconcile it
            // against PackageManager's installed version, then remove the APK that was just applied.
            shouldShowUpdateDialog = false
            viewModel.showedUpdateDialog = false
            updateDownloadState = UpdateDownloadState.Idle
            cleanupDownloadedUpdates(installedAppVersionName)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && getDownloadPlatform() == "android") {
                installedAppVersionName = getInstalledAppVersionName() ?: installedAppVersionName
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isUpToDate by viewModel.isUpToDate.collectAsStateWithLifecycle()
    LaunchedEffect(isUpToDate) {
        if (isUpToDate) {
            showToast(getString(Res.string.no_update), ToastGravity.Bottom)
        }
    }

    LaunchedEffect(Unit) {
        cleanupDownloadedUpdates(VersionManager.getVersionName())
    }

    LaunchedEffect(installedAppVersionName) {
        val lastSeen = appDataStoreManager.lastSeenChangelogVersion.first()
        if (lastSeen.isEmpty()) {
            appDataStoreManager.setLastSeenChangelogVersion(installedAppVersionName)
        } else if (lastSeen != installedAppVersionName) {
            val entries = loadChangelogEntries()
            val match = entries.firstOrNull { it.version == installedAppVersionName }
            if (match != null) {
                whatsNewEntry = match
            } else {
                appDataStoreManager.setLastSeenChangelogVersion(installedAppVersionName)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(navBackStackEntry) {
        Logger.d("MainActivity", "Current destination: ${navBackStackEntry?.destination?.route}")
        if (navBackStackEntry?.destination?.route?.contains("FullscreenDestination") == true) {
            isShowNowPlaylistScreen = false
        }
        // Wrapped counts as fullscreen for the same reason the video player does: it is a
        // full-bleed reel, and the rail and the mini player would sit on top of the card the user
        // is meant to be reading — and on top of every card captured as a share image.
        isInFullscreen = navBackStackEntry?.destination?.hierarchy?.any {
            it.hasRoute(FullscreenDestination::class) || it.hasRoute(WrappedDestination::class)
        } == true
    }
    var isScrolledToTop by rememberSaveable {
        mutableStateOf(false)
    }
    val isTablet = windowSize.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND)
    val isTabletLandscape = isTablet && currentOrientation() == Orientation.LANDSCAPE

    AppTheme(
        themeMode = themeMode,
        themeColorSource = themeColorSource,
        customThemeColor = parseThemeColorHex(customThemeColorHex),
        // Desktop is unconditionally true — the liquid-glass setting row is Android-only, and the
        // Desktop capsule player is glass by design. Same rule as MiniPlayer's useGlassSurface.
        liquidGlassEnabled = isLiquidGlassEnabled == TRUE || getPlatform() == Platform.Desktop,
    ) {
        if (!isOfficialBuild) {
            UnofficialBuildScreen()
            return@AppTheme
        }
        // Backdrop base must match the theme: white page → white glass, dark/AMOLED → black glass.
        // Read inside AppTheme so MaterialTheme reflects the resolved scheme (light background is #FFFFFF).
        val isLightScheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
        val backdrop = rememberBackdrop(if (isLightScheme) Color.White else Color.Black)

        // The desktop shell is a window colour with panels floating on it. The two schemes mirror
        // each other: the window takes the extreme (pure black / pure white) and the panel steps
        // one shade back towards the middle, so the panels read as raised either way.
        val desktopWindow = if (isLightScheme) desktopWindowLight else desktopWindowDark
        val desktopPanel =
            if (isLightScheme) MaterialTheme.colorScheme.surfaceContainer else desktopPanelDark
        Scaffold(
            // Watches for userStarted without consuming anything. Dialogs and sheets are windows or
            // layers of their own, so a press inside one (closing the update dialog, say) does not count.
            modifier =
                Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (!userStarted) {
                            val type = awaitPointerEvent(PointerEventPass.Initial).type
                            if (type == PointerEventType.Press || type == PointerEventType.Scroll) {
                                userStarted = true
                            }
                        }
                    }
                },
            containerColor =
                if (isDesktopShell) desktopWindow else MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isTablet) {
                    AnimatedVisibility(
                        isNavBarVisible,
                        enter = fadeIn() + slideInHorizontally(),
                        exit = fadeOut(),
                    ) {
                        // On Android both materials go through the folding bar, which draws the mini
                        // player itself. Desktop keeps the always-open flat bar under its own one.
                        val useFoldingBar = (getPlatform() == Platform.Android || isLiquidGlassEnabled == TRUE) && !com.mika.dspot.expect.ui.isOledTheme()
                        Column {
                            AnimatedVisibility(
                                isShowMiniPlayer && (!useFoldingBar || com.mika.dspot.expect.ui.isOledTheme()),
                                enter = fadeIn() + slideInHorizontally(),
                                exit = fadeOut(),
                            ) {
                                MiniPlayer(
                                    Modifier
                                        // 56dp card + the 4dp gap below.
                                        .height(60.dp)
                                        .fillMaxWidth()
                                        .padding(
                                            // The bottom bar's own 16dp, so both edges line up.
                                            horizontal = 16.dp,
                                        ).padding(
                                            bottom = 4.dp,
                                        ),
                                    backdrop = backdrop,
                                    navController = navController,
                                    onClick = {
                                        isShowNowPlaylistScreen = true
                                    },
                                    onClose = {
                                        viewModel.stopPlayer()
                                        viewModel.isServiceRunning = false
                                    },
                                )
                            }
                            if (useFoldingBar) {
                                LiquidGlassAppBottomNavigationBar(
                                    navController = navController,
                                    backdrop = backdrop,
                                    viewModel = viewModel,
                                    onOpenNowPlaying = { isShowNowPlaylistScreen = true },
                                    isScrolledToTop = isScrolledToTop,
                                    showAnalyticsTab = showAnalyticsTab,
                                    showMixForYouTab = showMixForYouTab,
                                    liquidGlass = isLiquidGlassEnabled == TRUE,
                                ) { klass ->
                                    viewModel.reloadDestination(klass)
                                }
                            } else {
                                AppBottomNavigationBar(
                                    navController = navController,
                                    showAnalyticsTab = showAnalyticsTab,
                                    showMixForYouTab = showMixForYouTab,
                                ) { klass ->
                                    viewModel.reloadDestination(klass)
                                }
                            }
                        }
                    }
                }
            },
            content = { innerPadding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (isLiquidGlassEnabled == TRUE && !isTablet) {
                                Modifier.layerBackdrop(backdrop)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Row(
                        Modifier.fillMaxSize(),
                    ) {
                        // Desktop uses a horizontal top nav bar instead of a sidebar rail.
                        if (isTablet && !isInFullscreen && !isDesktopShell) {
                            AppNavigationRail(
                                navController = navController,
                                showAnalyticsTab = showAnalyticsTab,
                                showMixForYouTab = showMixForYouTab,
                            ) { klass ->
                                viewModel.reloadDestination(klass)
                            }
                        }
                        // Desktop only: the content sits in its own rounded panel floating on a
                        // pure black window, Spotify style, while the rail stays flat black
                        // outside it. Phones keep one continuous surface — the inset only reads
                        // as deliberate when there is a window frame around it.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .weight(1f)
                                .then(
                                    if (isDesktopShell) {
                                        Modifier
                                            .background(desktopPanel)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Column(
                                Modifier.fillMaxSize(),
                            ) {
                                // Desktop top nav bar — shown instead of the sidebar rail.
                                if (isDesktopShell && !isInFullscreen) {
                                    DesktopTopNavigationBar(
                                        navController = navController,
                                        thumbnailUrl = nowPlayingScreenData.thumbnailURL,
                                        showAnalyticsTab = showAnalyticsTab,
                                        showMixForYouTab = showMixForYouTab,
                                    ) { klass ->
                                        viewModel.reloadDestination(klass)
                                    }
                                }
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .weight(1f)
                                        .then(
                                            // Desktop is unconditional: the floating capsule player is ALWAYS
                                            // liquid glass there, and glass with no recorded source draws as
                                            // plain transparency. Gating the source on the setting while the
                                            // capsule ignored it was exactly the nested-flag split that kept
                                            // the capsule see-through.
                                            if ((isLiquidGlassEnabled == TRUE || getPlatform() == Platform.Desktop) &&
                                                isTablet &&
                                                !isInFullscreen
                                            ) {
                                                Modifier.layerBackdrop(backdrop)
                                            } else {
                                                Modifier
                                            },
                                        ).hazeSource(hazeState),
                                ) {
                                    CompositionLocalProvider(
                                        LocalAppDialogOpen provides appDialogOpen,
                                        LocalNavController provides navController,
                                        LocalNowPlayingOpen provides isShowNowPlaylistScreen,
                                        LocalUserStarted provides userStarted,
                                    ) {
                                        AppNavigationGraph(
                                            innerPadding = innerPadding,
                                            navController = navController,
                                            hideNavBar = {
                                                isNavBarVisible = false
                                            },
                                            showNavBar = {
                                                isNavBarVisible = true
                                            },
                                            showNowPlayingSheet = {
                                                isShowNowPlaylistScreen = true
                                            },
                                            onScrolling = {
                                                isScrolledToTop = it
                                            },
                                        )
                                    }
                                }
                            }
                            this@Row.AnimatedVisibility(
                                modifier =
                                    Modifier
                                        .padding(innerPadding)
                                        .align(Alignment.BottomCenter),
                                visible = isShowMiniPlayer && isTablet && !isInFullscreen,
                                enter = fadeIn() + slideInHorizontally(),
                                exit = fadeOut(),
                            ) {
                                MiniPlayer(
                                    if (getPlatform() == Platform.Android) {
                                        Modifier
                                            // Glass keeps its 52dp card; the flat one is 56dp.
                                            .height(if (isLiquidGlassEnabled == TRUE) 56.dp else 60.dp)
                                            .fillMaxWidth(0.8f)
                                            .padding(
                                                horizontal = 12.dp,
                                            ).padding(
                                                bottom = 4.dp,
                                            )
                                    } else {
                                        Modifier
                                            .wrapContentWidth()
                                            .padding(bottom = 20.dp)
                                    },
                                    backdrop = backdrop,
                                    navController = navController,
                                    onClick = {
                                        isShowNowPlaylistScreen = true
                                    },
                                    onClose = {
                                        viewModel.stopPlayer()
                                        viewModel.isServiceRunning = false
                                    },
                                    // The page lives in the Now Playing panel, so the panel opens with it.
                                    onOpenFullscreenLyrics = {
                                        viewModel.requestFullscreenLyrics()
                                        isShowNowPlaylistScreen = true
                                    },
                                )
                            }
                        }
                        if (isTablet && isTabletLandscape && !isInFullscreen) {
                            AnimatedVisibility(
                                isShowNowPlaylistScreen,
                                enter = expandHorizontally() + fadeIn(),
                                exit = fadeOut() + shrinkHorizontally(),
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(0.35f),
                                ) {
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        Modifier
                                            .padding(
                                                innerPadding.copy(
                                                    start = 0.dp,
                                                    top = 0.dp,
                                                    bottom = 0.dp,
                                                ),
                                            ).then(
                                                // Matches the inset of the content panel so the two
                                                // read as a pair of floating cards, not one panel
                                                // with a seam down the middle.
                                                if (isDesktopShell) {
                                                    Modifier.padding(top = 8.dp, end = 8.dp, bottom = 8.dp)
                                                } else {
                                                    Modifier
                                                },
                                            ).clip(
                                                RoundedCornerShape(12.dp),
                                            ).then(
                                                if (isDesktopShell) {
                                                    Modifier.background(desktopPanel)
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    ) {
                                        ForceDarkContent {
                                            NowPlayingScreenContent(
                                                navController = navController,
                                                sharedViewModel = viewModel,
                                                isExpanded = true,
                                                dismissIcon = SimpIcons.ArrowForwardIos,
                                            ) {
                                                isShowNowPlaylistScreen = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isShowNowPlaylistScreen && !isTabletLandscape) {
                    ForceDarkContent {
                        NowPlayingScreen(
                            navController = navController,
                        ) {
                            isShowNowPlaylistScreen = false
                        }
                    }
                }

                if (sleepTimerState.isDone) {
                    Logger.w("MainActivity", "Sleep Timer Done: $sleepTimerState")
                    AlertDialog(
                        properties =
                            DialogProperties(
                                dismissOnBackPress = false,
                                dismissOnClickOutside = false,
                            ),
                        onDismissRequest = {
                            viewModel.stopSleepTimer()
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel.stopSleepTimer()
                            }) {
                                Text(
                                    stringResource(Res.string.yes),
                                    style = typo().bodySmall,
                                )
                            }
                        },
                        text = {
                            Text(
                                stringResource(Res.string.sleep_timer_off),
                                style = typo().labelSmall,
                            )
                        },
                        title = {
                            Text(
                                stringResource(Res.string.good_night),
                                style = typo().bodySmall,
                            )
                        },
                    )
                }

                whatsNewEntry?.let { entry ->
                    WhatsNewDialog(
                        entry = entry,
                        onDismiss = {
                            whatsNewEntry = null
                            whatsNewScope.launch {
                                appDataStoreManager.setLastSeenChangelogVersion(installedAppVersionName)
                            }
                        },
                        onSeeAllChanges = {
                            whatsNewEntry = null
                            whatsNewScope.launch {
                                appDataStoreManager.setLastSeenChangelogVersion(installedAppVersionName)
                            }
                            navController.navigate(ChangelogDestination)
                        },
                    )
                }

                if (shouldShowUpdateDialog) {
                    val response = updateData ?: return@Scaffold
                    LaunchedEffect(shouldShowUpdateDialog, response.tagName) {
                        if (updateDownloadState is UpdateDownloadState.Idle) {
                            val existingPath = getDownloadedUpdatePath(getUpdateFileName(response.tagName))
                            if (existingPath != null) {
                                updateDownloadState = UpdateDownloadState.ReadyToInstall(existingPath)
                            }
                        }
                    }
                    val isDownloading = updateDownloadState is UpdateDownloadState.Downloading
                    val isReadyToInstall = updateDownloadState is UpdateDownloadState.ReadyToInstall

                    AlertDialog(
                        properties =
                            DialogProperties(
                                dismissOnBackPress = !isDownloading,
                                dismissOnClickOutside = !isDownloading,
                            ),
                        onDismissRequest = {
                            if (!isDownloading) {
                                shouldShowUpdateDialog = false
                                viewModel.showedUpdateDialog = false
                                updateDownloadState = UpdateDownloadState.Idle
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !isDownloading,
                                onClick = {
                                    val currentState = updateDownloadState
                                    if (currentState is UpdateDownloadState.ReadyToInstall) {
                                        installDownloadedUpdate(currentState.filePath)
                                    } else {
                                        updateDownloadState = UpdateDownloadState.Downloading(0f, 0L, 0L)
                                        val downloadUrl = "https://dspot-web.vercel.app/api/download?platform=${getDownloadPlatform()}&v=${response.tagName}"
                                        val fileName = getUpdateFileName(response.tagName)
                                        startInAppUpdate(downloadUrl, fileName) { state ->
                                            updateDownloadState = state
                                            if (state is UpdateDownloadState.ReadyToInstall && getDownloadPlatform() == "android") {
                                                // Keep the existing Android flow: open the system installer after a verified download.
                                                installDownloadedUpdate(state.filePath)
                                            }
                                        }
                                    }
                                },
                            ) {
                                Text(
                                    when {
                                        isReadyToInstall -> "Install Now"
                                        isDownloading -> stringResource(Res.string.downloading)
                                        else -> stringResource(Res.string.download)
                                    },
                                    style = typo().bodySmall,
                                )
                            }
                        },
                        dismissButton = {
                            if (!isDownloading) {
                                TextButton(
                                    onClick = {
                                        shouldShowUpdateDialog = false
                                        viewModel.showedUpdateDialog = false
                                        updateDownloadState = UpdateDownloadState.Idle
                                    },
                                ) {
                                    Text(
                                        stringResource(Res.string.cancel),
                                        style = typo().bodySmall,
                                    )
                                }
                            }
                        },
                        title = {
                            Text(
                                stringResource(Res.string.update_available),
                                style = typo().labelSmall,
                            )
                        },
                        text = {
                            val formatted =
                                response.releaseTime?.let { input ->
                                    try {
                                        val instant = kotlin.time.Instant.parse(input)
                                        val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
                                        dateTime.format(
                                            LocalDateTime.Format {
                                                day()
                                                char(' ')
                                                monthName(MonthNames.ENGLISH_ABBREVIATED)
                                                char(' ')
                                                year()
                                                char(' ')
                                                hour()
                                                char(':')
                                                minute()
                                                char(':')
                                                second()
                                            },
                                        )
                                    } catch (e: Exception) {
                                        stringResource(Res.string.unknown)
                                    }
                                } ?: stringResource(Res.string.unknown)

                            val updateMessage =
                                runBlocking {
                                    getString(
                                        Res.string.update_message,
                                        response.tagName,
                                        formatted,
                                        // values-iw/values-in still carry an old %3$s; Compose Resources indexes
                                        // args without a bounds check, so omitting it crashes the dialog
                                        "",
                                    )
                                }
                            Column(
                                Modifier
                                    .heightIn(
                                        max = 400.dp,
                                    ).verticalScroll(
                                        rememberScrollState(),
                                    ),
                            ) {
                                when (val state = updateDownloadState) {
                                    is UpdateDownloadState.Downloading -> {
                                        val currentMb = (state.bytesDownloaded / (1024 * 1024)).toString()
                                        val progressText = if (state.totalBytes > 0) {
                                            val totalMb = (state.totalBytes / (1024 * 1024)).toString()
                                            val percent = (state.progress * 100).toInt()
                                            "Downloading: $percent% ($currentMb MB / $totalMb MB)"
                                        } else {
                                            "Downloading: $currentMb MB"
                                        }

                                        Text(
                                            text = progressText,
                                            style = typo().labelMedium,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        )
                                        if (state.progress >= 0f) {
                                            LinearProgressIndicator(
                                                progress = { state.progress },
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                            )
                                        }
                                    }
                                    is UpdateDownloadState.ReadyToInstall -> {
                                        Column(modifier = Modifier.padding(bottom = 12.dp)) {
                                            Text(
                                                text = "Download complete! Click 'Install Now' to apply the update.",
                                                style = typo().labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "📁 Saved to: ${state.filePath}",
                                                style = typo().bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    is UpdateDownloadState.Error -> {
                                        val displayError = if (state.message.contains("http", ignoreCase = true) || state.message.contains("timeout", ignoreCase = true)) {
                                            "Connection timeout. Please check your network and try again."
                                        } else {
                                            state.message
                                        }
                                        Text(
                                            text = "Download failed: $displayError",
                                            style = typo().labelMedium,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(bottom = 12.dp),
                                        )
                                    }
                                    else -> {}
                                }

                                Text(
                                    text = updateMessage,
                                    style = typo().labelMedium,
                                    modifier =
                                        Modifier.padding(
                                            vertical = 8.dp,
                                        ),
                                )

                                val cleanedChangelog = remember(response.body) {
                                    val lines = response.body.lines()
                                        .filterNot { line ->
                                            val lower = line.lowercase()
                                            lower.contains("full changelog") ||
                                                lower.contains("github.com") ||
                                                lower.contains("/compare/")
                                        }
                                        .joinToString("\n")
                                        .trim()

                                    if (lines.isNotBlank()) {
                                        lines
                                    } else {
                                        "### What's New\n• Performance improvements and bug fixes\n• UI and audio playback enhancements\n• Stability and reliability updates"
                                    }
                                }

                                Markdown(
                                    cleanedChangelog,
                                    typography =
                                        markdownTypography(
                                            h1 = typo().labelLarge,
                                            h2 = typo().labelMedium,
                                            h3 = typo().labelSmall,
                                            text = typo().bodySmall,
                                            bullet = typo().bodySmall,
                                            paragraph = typo().bodySmall,
                                            textLink =
                                                TextLinkStyles(
                                                    SpanStyle(
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Normal,
                                                        fontFamily = fontFamily(),
                                                        textDecoration = TextDecoration.Underline,
                                                    ),
                                                ),
                                        ),
                                )
                            }
                        },
                    )
                }

                if (showNotificationPermissionDialog || showDesktopNotificationPermissionDialog) {
                    var doNotShowAgain by remember { mutableStateOf(false) }
                    val dismissPermissionDialog = {
                        if (showDesktopNotificationPermissionDialog) {
                            onDismissDesktopNotificationPermissionDialog(doNotShowAgain)
                        } else {
                            viewModel.dismissNotificationPermissionDialog(doNotShowAgain)
                        }
                    }
                    AlertDialog(
                        onDismissRequest = {
                            dismissPermissionDialog()
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (showDesktopNotificationPermissionDialog) {
                                        onOpenDesktopNotificationSettings(doNotShowAgain)
                                    } else {
                                        viewModel.dismissNotificationPermissionDialog(doNotShowAgain)
                                    }
                                },
                            ) {
                                Text(
                                    stringResource(
                                        if (showDesktopNotificationPermissionDialog) {
                                            Res.string.settings
                                        } else {
                                            Res.string.yes
                                        },
                                    ),
                                    style = typo().bodySmall,
                                )
                            }
                        },
                        dismissButton =
                            if (showDesktopNotificationPermissionDialog) {
                                {
                                    TextButton(onClick = dismissPermissionDialog) {
                                        Text(
                                            stringResource(Res.string.cancel),
                                            style = typo().bodySmall,
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        title = {
                            Text(
                                stringResource(Res.string.notification),
                                style = typo().labelSmall,
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    stringResource(Res.string.this_app_needs_to_access_your_notification),
                                    style = typo().bodySmall,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .clickable { doNotShowAgain = !doNotShowAgain }
                                            .fillMaxWidth(),
                                ) {
                                    Checkbox(
                                        checked = doNotShowAgain,
                                        onCheckedChange = { doNotShowAgain = it },
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        stringResource(Res.string.do_not_show_again),
                                        style = typo().bodySmall,
                                    )
                                }
                            }
                        },
                    )
                }
            },
        )
    }
}
