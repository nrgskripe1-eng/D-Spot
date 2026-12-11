package com.mika.dspot.ui.screen.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.mika.domain.manager.DataStoreManager
import com.mika.dspot.Platform
import com.mika.dspot.getPlatform
import com.mika.dspot.ui.component.SettingGroup
import com.mika.dspot.ui.component.SettingItem
import com.mika.dspot.ui.component.YouTubeAccountDialog
import com.mika.dspot.ui.icon.AutoGraph
import com.mika.dspot.ui.icon.ArrowForwardIos
import com.mika.dspot.ui.icon.GraphicEq
import com.mika.dspot.ui.icon.MusicCast
import com.mika.dspot.ui.icon.Person
import com.mika.dspot.ui.icon.PlayCircle
import com.mika.dspot.ui.icon.SimpIcons
import com.mika.dspot.ui.navigation.destination.home.AnalyticsDestination
import com.mika.dspot.ui.navigation.destination.home.HomeDestination
import com.mika.dspot.ui.navigation.destination.library.LibraryDestination
import com.mika.dspot.ui.navigation.destination.login.LastfmLoginDestination
import com.mika.dspot.ui.navigation.destination.login.LoginDestination
import com.mika.dspot.ui.navigation.destination.login.SpotifyLoginDestination
import com.mika.dspot.ui.screen.home.DesktopNavPill
import com.mika.dspot.ui.theme.typo
import com.mika.dspot.viewModel.HomeViewModel
import com.mika.dspot.viewModel.SettingsViewModel
import dspot.composeapp.generated.resources.Res
import dspot.composeapp.generated.resources.account
import dspot.composeapp.generated.resources.analytics
import dspot.composeapp.generated.resources.discord_integration
import dspot.composeapp.generated.resources.enable_rich_presence
import dspot.composeapp.generated.resources.enable_scrobbling
import dspot.composeapp.generated.resources.lastfm_integration
import dspot.composeapp.generated.resources.log_in_to_discord
import dspot.composeapp.generated.resources.log_in_to_lastfm
import dspot.composeapp.generated.resources.log_in_to_spotify
import dspot.composeapp.generated.resources.log_out_from_discord
import dspot.composeapp.generated.resources.log_out_from_lastfm
import dspot.composeapp.generated.resources.log_out_from_spotify
import dspot.composeapp.generated.resources.logged_in
import dspot.composeapp.generated.resources.logged_in_as
import dspot.composeapp.generated.resources.manage_your_youtube_accounts
import dspot.composeapp.generated.resources.rich_presence_info
import dspot.composeapp.generated.resources.scrobbling_info
import dspot.composeapp.generated.resources.send_back_listening_data_to_google
import dspot.composeapp.generated.resources.sign_in
import dspot.composeapp.generated.resources.animated_artwork_info
import dspot.composeapp.generated.resources.canvas_info
import dspot.composeapp.generated.resources.enable_animated_artwork
import dspot.composeapp.generated.resources.enable_canvas
import dspot.composeapp.generated.resources.enable_spotify_lyrics
import dspot.composeapp.generated.resources.spotify
import dspot.composeapp.generated.resources.spotify_lyrícs_info
import dspot.composeapp.generated.resources.upload_your_listening_history_to_youtube_music_server_it_will_make_yt_music_recommendation_system_better_working_only_if_logged_in
import dspot.composeapp.generated.resources.youtube_account
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountHubScreen(
    innerPadding: PaddingValues,
    navController: NavController,
    settingsViewModel: SettingsViewModel = koinViewModel(),
    homeViewModel: HomeViewModel = koinViewModel(),
) {
    val accountInfo by homeViewModel.accountInfo.collectAsStateWithLifecycle()
    val isYouTubeLoggedIn by settingsViewModel.loggedIn.collectAsStateWithLifecycle()
    val spotifyLoggedIn by settingsViewModel.spotifyLogIn.collectAsStateWithLifecycle()
    val discordLoggedIn by settingsViewModel.discordLoggedIn.collectAsStateWithLifecycle()
    val richPresenceEnabled by settingsViewModel.richPresenceEnabled.collectAsStateWithLifecycle()
    val lastfmLoggedIn by settingsViewModel.lastfmLoggedIn.collectAsStateWithLifecycle()
    val lastfmUsername by settingsViewModel.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by settingsViewModel.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val localTrackingEnabled by settingsViewModel.localTrackingEnabled.collectAsStateWithLifecycle(initialValue = true)
    val sendData by remember { settingsViewModel.sendBackToGoogle.map { it == DataStoreManager.TRUE } }.collectAsStateWithLifecycle(initialValue = false)
    val spotifyLyrics by settingsViewModel.spotifyLyrics.collectAsStateWithLifecycle()
    val spotifyCanvas by settingsViewModel.spotifyCanvas.collectAsStateWithLifecycle()
    val amAnimatedArtwork by settingsViewModel.amAnimatedArtwork.collectAsStateWithLifecycle()

    var showYouTubeAccountDialog by rememberSaveable { mutableStateOf(false) }

    if (showYouTubeAccountDialog) {
        YouTubeAccountDialog(
            viewModel = settingsViewModel,
            navController = navController,
            onDismissRequest = { showYouTubeAccountDialog = false },
        )
    }

    val basisAlertData by settingsViewModel.basicAlertData.collectAsStateWithLifecycle()
    if (basisAlertData != null) {
        val alertBasicState = basisAlertData ?: return
        AlertDialog(
            onDismissRequest = { settingsViewModel.setBasicAlertData(null) },
            title = {
                Text(
                    text = alertBasicState.title,
                    style = typo().titleSmall,
                )
            },
            text = {
                if (alertBasicState.message != null) {
                    Text(text = alertBasicState.message)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        alertBasicState.confirm.second.invoke()
                        settingsViewModel.setBasicAlertData(null)
                    },
                ) {
                    Text(text = alertBasicState.confirm.first)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        settingsViewModel.setBasicAlertData(null)
                    },
                ) {
                    Text(text = alertBasicState.dismiss)
                }
            },
        )
    }

    Scaffold(
        modifier = Modifier.padding(innerPadding),
        topBar = {
            Column {
                if (getPlatform() == Platform.Desktop) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF13141A))
                                    .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            DesktopNavPill(
                                label = "Home",
                                selected = false,
                                onClick = {
                                    navController.navigate(HomeDestination) {
                                        popUpTo(HomeDestination) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                            DesktopNavPill(
                                label = "Library",
                                selected = false,
                                onClick = {
                                    navController.navigate(LibraryDestination) {
                                        popUpTo(HomeDestination) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                            val accountAvatar = accountInfo?.second
                            val accountName = accountInfo?.first
                            DesktopNavPill(
                                label = if (!accountName.isNullOrEmpty()) accountName else "Account",
                                selected = true,
                                leadingContent = {
                                    if (!accountAvatar.isNullOrEmpty()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalPlatformContext.current)
                                                .data(accountAvatar)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape),
                                        )
                                    }
                                },
                                onClick = { /* already here */ },
                            )
                        }
                    }
                }
                if (getPlatform() != Platform.Desktop) {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(Res.string.account),
                                style = typo().titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                        ),
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { contentPadding ->
        if (getPlatform() == Platform.Desktop) {
            DesktopAccountSettings(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                accountName = accountInfo?.first?.takeIf { it.isNotEmpty() }
                    ?: stringResource(Res.string.account),
                avatarUrl = accountInfo?.second,
                isYouTubeLoggedIn = isYouTubeLoggedIn == DataStoreManager.TRUE,
                sendData = sendData to { settingsViewModel.setSendBackToGoogle(it) },
                spotifyLoggedIn = spotifyLoggedIn,
                spotifyLyrics = spotifyLyrics,
                spotifyCanvas = spotifyCanvas,
                animatedArtwork = amAnimatedArtwork,
                lastfmAvailable = settingsViewModel.lastfmAvailable,
                lastfmLoggedIn = lastfmLoggedIn,
                lastfmUsername = lastfmUsername,
                lastfmScrobbleEnabled = lastfmScrobbleEnabled,
                onAnalytics = { navController.navigate(AnalyticsDestination) },
                onManageYouTube = {
                    settingsViewModel.getAllGoogleAccount()
                    showYouTubeAccountDialog = true
                },
                onSpotifyLogin = {
                    if (spotifyLoggedIn) {
                        settingsViewModel.confirmLogOut(
                            confirmLabel = runBlocking { getString(Res.string.log_out_from_spotify) },
                        ) { settingsViewModel.setSpotifyLogIn(false) }
                    } else {
                        navController.navigate(SpotifyLoginDestination)
                    }
                },
                onSpotifyLyricsChanged = { settingsViewModel.setSpotifyLyrics(it) },
                onSpotifyCanvasChanged = { settingsViewModel.setSpotifyCanvas(it) },
                onAnimatedArtworkChanged = { settingsViewModel.setAMAnimatedArtwork(it) },
                onLastfmLogin = {
                    if (lastfmLoggedIn) {
                        settingsViewModel.confirmLogOut(
                            confirmLabel = runBlocking { getString(Res.string.log_out_from_lastfm) },
                        ) { settingsViewModel.logOutLastfm() }
                    } else {
                        navController.navigate(LastfmLoginDestination)
                    }
                },
                onLastfmScrobbleChanged = { settingsViewModel.setLastfmScrobbleEnabled(it) },
            )
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Profile Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val avatarUrl = accountInfo?.second
                        if (!avatarUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalPlatformContext.current)
                                    .data(avatarUrl)
                                    .crossfade(300)
                                    .build(),
                                placeholder = rememberVectorPainter(SimpIcons.Person),
                                error = rememberVectorPainter(SimpIcons.Person),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(56.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = SimpIcons.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(16.dp))

                        Column(Modifier.weight(1f)) {
                            val name = accountInfo?.first
                            Text(
                                text = if (!name.isNullOrEmpty()) name else stringResource(Res.string.account),
                                style = typo().titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isYouTubeLoggedIn == DataStoreManager.TRUE) {
                                    stringResource(Res.string.logged_in)
                                } else {
                                    stringResource(Res.string.sign_in)
                                },
                                style = typo().bodySmall,
                                color = if (isYouTubeLoggedIn == DataStoreManager.TRUE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Analytics Hub Entry Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            navController.navigate(AnalyticsDestination)
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = SimpIcons.AutoGraph,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.analytics),
                                style = typo().titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Your listening trends and insights",
                                style = typo().bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // YouTube / Google Services
            item {
                SettingGroup(title = stringResource(Res.string.youtube_account)) {
                    SettingItem(
                        title = stringResource(Res.string.youtube_account),
                        subtitle = stringResource(Res.string.manage_your_youtube_accounts),
                        onClick = {
                            settingsViewModel.getAllGoogleAccount()
                            showYouTubeAccountDialog = true
                        },
                    )
                    SettingItem(
                        title = stringResource(Res.string.send_back_listening_data_to_google),
                        subtitle = stringResource(
                            Res.string.upload_your_listening_history_to_youtube_music_server_it_will_make_yt_music_recommendation_system_better_working_only_if_logged_in,
                        ),
                        smallSubtitle = true,
                        switch = (sendData to { settingsViewModel.setSendBackToGoogle(it) }),
                    )
                }
            }

            // Spotify
            item {
                SettingGroup(title = stringResource(Res.string.spotify)) {
                    SettingItem(
                        title = if (spotifyLoggedIn) {
                            stringResource(Res.string.log_out_from_spotify)
                        } else {
                            stringResource(Res.string.log_in_to_spotify)
                        },
                        subtitle = if (spotifyLoggedIn) {
                            stringResource(Res.string.logged_in)
                        } else {
                            "Sync lyrics and Canvas"
                        },
                        onClick = {
                            if (spotifyLoggedIn) {
                                settingsViewModel.confirmLogOut(
                                    confirmLabel = runBlocking { getString(Res.string.log_out_from_spotify) },
                                ) { settingsViewModel.setSpotifyLogIn(false) }
                            } else {
                                navController.navigate(SpotifyLoginDestination)
                            }
                        },
                    )
                    SettingItem(
                        title = stringResource(Res.string.enable_spotify_lyrics),
                        subtitle = stringResource(Res.string.spotify_lyrícs_info),
                        switch = (spotifyLyrics to { settingsViewModel.setSpotifyLyrics(it) }),
                        isEnable = spotifyLoggedIn,
                    )
                    SettingItem(
                        title = stringResource(Res.string.enable_canvas),
                        subtitle = stringResource(Res.string.canvas_info),
                        switch = (spotifyCanvas to { settingsViewModel.setSpotifyCanvas(it) }),
                        isEnable = spotifyLoggedIn,
                    )
                    SettingItem(
                        title = stringResource(Res.string.enable_animated_artwork),
                        subtitle = stringResource(Res.string.animated_artwork_info),
                        switch = (amAnimatedArtwork to { settingsViewModel.setAMAnimatedArtwork(it) }),
                    )
                }
            }

            // Last.fm (gated on lastfmAvailable for FOSS vs Full builds)
            if (settingsViewModel.lastfmAvailable) {
                item {
                    SettingGroup(title = stringResource(Res.string.lastfm_integration)) {
                        SettingItem(
                            title = if (lastfmLoggedIn) {
                                stringResource(Res.string.log_out_from_lastfm)
                            } else {
                                stringResource(Res.string.log_in_to_lastfm)
                            },
                            subtitle = if (lastfmLoggedIn) {
                                stringResource(Res.string.logged_in_as, lastfmUsername)
                            } else {
                                "Scrobble your listening history"
                            },
                            onClick = {
                                if (lastfmLoggedIn) {
                                    settingsViewModel.confirmLogOut(
                                        confirmLabel = runBlocking { getString(Res.string.log_out_from_lastfm) },
                                    ) { settingsViewModel.logOutLastfm() }
                                } else {
                                    navController.navigate(LastfmLoginDestination)
                                }
                            },
                        )
                        SettingItem(
                            title = stringResource(Res.string.enable_scrobbling),
                            subtitle = stringResource(Res.string.scrobbling_info),
                            switch = (lastfmScrobbleEnabled to { settingsViewModel.setLastfmScrobbleEnabled(it) }),
                            isEnable = lastfmLoggedIn,
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
            }
        }
        }
    }
}

private enum class DesktopAccountSection(val label: String) {
    OVERVIEW("Overview"),
    YOUTUBE("YouTube"),
    SPOTIFY("Spotify"),
    LASTFM("Last.fm"),
}

@Composable
private fun DesktopAccountSettings(
    modifier: Modifier,
    accountName: String,
    avatarUrl: String?,
    isYouTubeLoggedIn: Boolean,
    sendData: Pair<Boolean, (Boolean) -> Unit>,
    spotifyLoggedIn: Boolean,
    spotifyLyrics: Boolean,
    spotifyCanvas: Boolean,
    animatedArtwork: Boolean,
    lastfmAvailable: Boolean,
    lastfmLoggedIn: Boolean,
    lastfmUsername: String,
    lastfmScrobbleEnabled: Boolean,
    onAnalytics: () -> Unit,
    onManageYouTube: () -> Unit,
    onSpotifyLogin: () -> Unit,
    onSpotifyLyricsChanged: (Boolean) -> Unit,
    onSpotifyCanvasChanged: (Boolean) -> Unit,
    onAnimatedArtworkChanged: (Boolean) -> Unit,
    onLastfmLogin: () -> Unit,
    onLastfmScrobbleChanged: (Boolean) -> Unit,
) {
    var selectedSectionName by rememberSaveable { mutableStateOf(DesktopAccountSection.YOUTUBE.name) }
    val selectedSection = DesktopAccountSection.values().firstOrNull { it.name == selectedSectionName }
        ?: DesktopAccountSection.OVERVIEW

    Row(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.width(220.dp).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(Res.string.account),
                style = typo().titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 14.dp, bottom = 14.dp),
            )
            DesktopAccountSection.values()
                .filter { lastfmAvailable || it != DesktopAccountSection.LASTFM }
                .forEach { section ->
                    val selected = section == selectedSection
                    val icon = when (section) {
                        DesktopAccountSection.OVERVIEW -> SimpIcons.AutoGraph
                        DesktopAccountSection.YOUTUBE -> SimpIcons.PlayCircle
                        DesktopAccountSection.SPOTIFY -> SimpIcons.MusicCast
                        DesktopAccountSection.LASTFM -> SimpIcons.GraphicEq
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { selectedSectionName = section.name },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = section.label,
                                style = typo().bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = SimpIcons.ArrowForwardIos,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selectedSection != DesktopAccountSection.YOUTUBE) item {
                Text(
                    text = selectedSection.label,
                    style = typo().headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            when (selectedSection) {
                DesktopAccountSection.OVERVIEW -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Card(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!avatarUrl.isNullOrEmpty()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalPlatformContext.current)
                                                .data(avatarUrl).crossfade(300).build(),
                                            placeholder = rememberVectorPainter(SimpIcons.Person),
                                            error = rememberVectorPainter(SimpIcons.Person),
                                            contentDescription = null,
                                            modifier = Modifier.size(56.dp).clip(CircleShape),
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier.size(56.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(SimpIcons.Person, contentDescription = null, modifier = Modifier.size(32.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(16.dp))
                                    Column {
                                        Text(accountName, style = typo().titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (isYouTubeLoggedIn) stringResource(Res.string.logged_in)
                                            else stringResource(Res.string.sign_in),
                                            style = typo().bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Card(
                                modifier = Modifier.weight(1f).clickable(onClick = onAnalytics),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(44.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(SimpIcons.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Text(stringResource(Res.string.analytics), style = typo().titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Your listening trends and insights", style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            DesktopServiceShortcut(
                                title = "YouTube",
                                status = if (isYouTubeLoggedIn) stringResource(Res.string.logged_in) else stringResource(Res.string.sign_in),
                                modifier = Modifier.weight(1f),
                                onClick = { selectedSectionName = DesktopAccountSection.YOUTUBE.name },
                            )
                            DesktopServiceShortcut(
                                title = "Spotify",
                                status = if (spotifyLoggedIn) stringResource(Res.string.logged_in) else "Not connected",
                                modifier = Modifier.weight(1f),
                                onClick = { selectedSectionName = DesktopAccountSection.SPOTIFY.name },
                            )
                            if (lastfmAvailable) {
                                DesktopServiceShortcut(
                                    title = "Last.fm",
                                    status = if (lastfmLoggedIn) stringResource(Res.string.logged_in) else "Not connected",
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectedSectionName = DesktopAccountSection.LASTFM.name },
                                )
                            }
                        }
                    }
                }
                DesktopAccountSection.YOUTUBE -> item {
                    DesktopYouTubePanel(
                        accountName = accountName,
                        avatarUrl = avatarUrl,
                        connected = isYouTubeLoggedIn,
                        sendData = sendData,
                        lastfmAvailable = lastfmAvailable,
                        spotifyLoggedIn = spotifyLoggedIn,
                        lastfmLoggedIn = lastfmLoggedIn,
                        onManageYouTube = onManageYouTube,
                        onSendDataChanged = sendData.second,
                        onSpotify = { selectedSectionName = DesktopAccountSection.SPOTIFY.name },
                        onLastfm = { selectedSectionName = DesktopAccountSection.LASTFM.name },
                    )
                }
                DesktopAccountSection.SPOTIFY -> item {
                    SettingGroup(title = stringResource(Res.string.spotify)) {
                        SettingItem(
                            title = if (spotifyLoggedIn) stringResource(Res.string.log_out_from_spotify) else stringResource(Res.string.log_in_to_spotify),
                            subtitle = if (spotifyLoggedIn) stringResource(Res.string.logged_in) else "Sync lyrics and Canvas",
                            onClick = onSpotifyLogin,
                        )
                        SettingItem(title = stringResource(Res.string.enable_spotify_lyrics), subtitle = stringResource(Res.string.spotify_lyrícs_info), switch = spotifyLyrics to onSpotifyLyricsChanged, isEnable = spotifyLoggedIn)
                        SettingItem(title = stringResource(Res.string.enable_canvas), subtitle = stringResource(Res.string.canvas_info), switch = spotifyCanvas to onSpotifyCanvasChanged, isEnable = spotifyLoggedIn)
                        SettingItem(title = stringResource(Res.string.enable_animated_artwork), subtitle = stringResource(Res.string.animated_artwork_info), switch = animatedArtwork to onAnimatedArtworkChanged)
                    }
                }
                DesktopAccountSection.LASTFM -> if (lastfmAvailable) item {
                    LastfmSettingsGroup(lastfmLoggedIn, lastfmUsername, lastfmScrobbleEnabled, onLastfmLogin, onLastfmScrobbleChanged)
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DesktopYouTubePanel(
    accountName: String,
    avatarUrl: String?,
    connected: Boolean,
    sendData: Pair<Boolean, (Boolean) -> Unit>,
    lastfmAvailable: Boolean,
    spotifyLoggedIn: Boolean,
    lastfmLoggedIn: Boolean,
    onManageYouTube: () -> Unit,
    onSendDataChanged: (Boolean) -> Unit,
    onSpotify: () -> Unit,
    onLastfm: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                imageVector = SimpIcons.PlayCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Text("YouTube", style = typo().headlineSmall, fontWeight = FontWeight.Bold)
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            if (connected) Color(0xFF50C878) else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                    Text(
                        text = if (connected) stringResource(Res.string.logged_in) else stringResource(Res.string.sign_in),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalPlatformContext.current).data(avatarUrl).crossfade(300).build(),
                        placeholder = rememberVectorPainter(SimpIcons.Person),
                        error = rememberVectorPainter(SimpIcons.Person),
                        contentDescription = null,
                        modifier = Modifier.size(52.dp).clip(CircleShape),
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(SimpIcons.Person, contentDescription = null, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(accountName, style = typo().titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (connected) stringResource(Res.string.logged_in) else stringResource(Res.string.sign_in),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onManageYouTube) {
                    Text(stringResource(Res.string.manage_your_youtube_accounts))
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            SettingItem(
                title = stringResource(Res.string.send_back_listening_data_to_google),
                subtitle = stringResource(Res.string.upload_your_listening_history_to_youtube_music_server_it_will_make_yt_music_recommendation_system_better_working_only_if_logged_in),
                smallSubtitle = true,
                switch = sendData.first to onSendDataChanged,
            )
        }

        if (lastfmAvailable) {
            Text(
                text = "Other services",
                style = typo().titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                DesktopOtherServiceRow("Spotify", if (spotifyLoggedIn) stringResource(Res.string.logged_in) else "Not connected", SimpIcons.MusicCast, onSpotify)
                DesktopOtherServiceRow("Last.fm", if (lastfmLoggedIn) stringResource(Res.string.logged_in) else "Not connected", SimpIcons.GraphicEq, onLastfm)
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                DesktopOtherServiceRow("Spotify", if (spotifyLoggedIn) stringResource(Res.string.logged_in) else "Not connected", SimpIcons.MusicCast, onSpotify)
            }
        }
    }
}

@Composable
private fun DesktopOtherServiceRow(
    title: String,
    status: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(title, style = typo().titleSmall, fontWeight = FontWeight.SemiBold)
        Text(status, style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Icon(SimpIcons.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun DesktopServiceShortcut(
    title: String,
    status: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = typo().titleSmall, fontWeight = FontWeight.SemiBold)
            Text(status, style = typo().bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LastfmSettingsGroup(
    loggedIn: Boolean,
    username: String,
    scrobbleEnabled: Boolean,
    onLogin: () -> Unit,
    onScrobbleChanged: (Boolean) -> Unit,
) {
    SettingGroup(title = stringResource(Res.string.lastfm_integration)) {
        SettingItem(
            title = if (loggedIn) stringResource(Res.string.log_out_from_lastfm) else stringResource(Res.string.log_in_to_lastfm),
            subtitle = if (loggedIn) stringResource(Res.string.logged_in_as, username) else "Scrobble your listening history",
            onClick = onLogin,
        )
        SettingItem(
            title = stringResource(Res.string.enable_scrobbling),
            subtitle = stringResource(Res.string.scrobbling_info),
            switch = scrobbleEnabled to onScrobbleChanged,
            isEnable = loggedIn,
        )
    }
}

@Preview
@Composable
fun AccountHubPreview() {
    MaterialTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Account",
                    style = typo().titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = SimpIcons.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text("D-Spot User", style = typo().titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Signed in", style = typo().bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
