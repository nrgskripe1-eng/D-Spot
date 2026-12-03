package com.mika.dspot.ui.component.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.mika.dspot.Platform
import com.mika.dspot.expect.generateAndShareStoryVideo
import com.mika.dspot.expect.saveImageToDevice
import com.mika.dspot.expect.shareImage
import com.mika.dspot.expect.ui.rememberSaveImagePermission
import com.mika.dspot.expect.ui.toPngByteArray
import com.mika.dspot.getPlatform
import com.mika.dspot.ui.component.capture.capturable
import com.mika.dspot.ui.component.capture.rememberCaptureController
import com.mika.dspot.ui.component.lyrics.ShareLyricsPill
import com.mika.dspot.ui.component.lyrics.ShareLyricsSheetHeader
import com.mika.dspot.ui.component.lyrics.shareCardContentColor
import com.mika.dspot.ui.component.lyrics.shareTintOn
import com.mika.dspot.ui.icon.Download
import com.mika.dspot.ui.icon.PlayArrow
import com.mika.dspot.ui.icon.Share
import com.mika.dspot.ui.icon.SimpIcons
import dspot.composeapp.generated.resources.Res
import dspot.composeapp.generated.resources.generating_video
import dspot.composeapp.generated.resources.share_as_video
import dspot.composeapp.generated.resources.share_lyrics_permission_denied
import dspot.composeapp.generated.resources.share_lyrics_save
import dspot.composeapp.generated.resources.share_lyrics_save_failed
import dspot.composeapp.generated.resources.share_lyrics_saved
import dspot.composeapp.generated.resources.share_lyrics_saved_desktop
import dspot.composeapp.generated.resources.share_lyrics_share_action
import dspot.composeapp.generated.resources.share_lyrics_share_failed
import dspot.composeapp.generated.resources.share_to_story
import kotlinx.coroutines.launch
import multiplatform.network.cmptoast.ToastGravity
import multiplatform.network.cmptoast.showToast
import org.jetbrains.compose.resources.stringResource
import kotlin.random.Random

/**
 * Bottom sheet to preview and share the D-Spot Story card for Instagram Stories,
 * Facebook My Day, or other apps — supporting both static Image and Video Story (.mp4 with audio).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryShareSheet(
    songTitle: String,
    artistName: String,
    artwork: ImageBitmap?,
    seedColor: Color,
    contentUrl: String?,
    videoId: String,
    startPositionMs: Long,
    onDismiss: () -> Unit,
    albumName: String? = null,
    lyricLine: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val captureController = rememberCaptureController()
    val surfaceBrush =
        remember(seedColor) {
            Brush.verticalGradient(listOf(seedColor, lerp(seedColor, Color.Black, 0.82f)))
        }
    val content = seedColor.shareCardContentColor()
    val onFilled = seedColor.shareTintOn(content)

    val title = stringResource(Res.string.share_to_story)
    val savedMessage =
        stringResource(
            if (getPlatform() == Platform.Desktop) Res.string.share_lyrics_saved_desktop else Res.string.share_lyrics_saved,
        )
    val saveFailedMessage = stringResource(Res.string.share_lyrics_save_failed)
    val shareFailedMessage = stringResource(Res.string.share_lyrics_share_failed)
    val permissionDeniedMessage = stringResource(Res.string.share_lyrics_permission_denied)
    val generatingVideoMessage = stringResource(Res.string.generating_video)
    val randomId = remember { Random.nextInt(100_000, 999_999) }
    val imageFileName = "dspot_story_$randomId.png"
    val videoFileName = "dspot_story_$randomId.mp4"

    val savePermission =
        rememberSaveImagePermission { granted ->
            if (!granted) {
                showToast(permissionDeniedMessage, ToastGravity.Bottom)
                busy = false
                return@rememberSaveImagePermission
            }
            scope.launch {
                val bytes = captureController.captureAsync().await().toPngByteArray()
                val ok = bytes != null && saveImageToDevice(bytes, imageFileName)
                showToast(if (ok) savedMessage else saveFailedMessage, ToastGravity.Bottom)
                busy = false
            }
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = .6f),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(surfaceBrush)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            ShareLyricsSheetHeader(
                title = title,
                subtitle = null,
                content = content,
                onClose = onDismiss,
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                StoryShareCard(
                    songTitle = songTitle,
                    artistName = artistName,
                    artwork = artwork,
                    background = seedColor,
                    albumName = albumName,
                    lyricLine = lyricLine,
                    isSpinning = false,
                    modifier = Modifier.capturable(captureController),
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    ShareLyricsPill(
                        text = stringResource(Res.string.share_lyrics_save),
                        icon = SimpIcons.Download,
                        container = Color.Transparent,
                        label = content,
                        outlined = true,
                        onClick = {
                            if (!busy) {
                                busy = true
                                savePermission.requestIfNeeded()
                            }
                        },
                    )
                    ShareLyricsPill(
                        text = stringResource(Res.string.share_lyrics_share_action),
                        icon = SimpIcons.Share,
                        container = Color.Transparent,
                        label = content,
                        outlined = true,
                        onClick = {
                            if (!busy) {
                                busy = true
                                scope.launch {
                                    val bytes = captureController.captureAsync().await().toPngByteArray()
                                    val ok = bytes != null && shareImage(bytes, imageFileName, title, contentUrl = contentUrl)
                                    if (!ok) showToast(shareFailedMessage, ToastGravity.Bottom)
                                    busy = false
                                }
                            }
                        },
                    )
                    ShareLyricsPill(
                        text = stringResource(Res.string.share_as_video),
                        icon = SimpIcons.PlayArrow,
                        container = content,
                        label = onFilled,
                        onClick = {
                            if (!busy) {
                                busy = true
                                showToast(generatingVideoMessage, ToastGravity.Bottom)
                                scope.launch {
                                    val bytes = captureController.captureAsync().await().toPngByteArray()
                                    val ok = bytes != null && generateAndShareStoryVideo(
                                        cardImageBytes = bytes,
                                        videoId = videoId,
                                        startPositionMs = startPositionMs,
                                        fileName = videoFileName,
                                        chooserTitle = title,
                                        contentUrl = contentUrl,
                                    )
                                    if (!ok) showToast(shareFailedMessage, ToastGravity.Bottom)
                                    busy = false
                                }
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

