package com.mika.dspot.expect

import android.content.ContentValues
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.mika.domain.manager.DataStoreManager
import com.mika.domain.repository.StreamRepository
import com.mika.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform.getKoin
import java.io.File
import java.nio.ByteBuffer

private const val TAG = "ShareImage"
private const val MIME_PNG = "image/png"
private const val ALBUM = "D-Spot"

actual suspend fun saveImageToDevice(
    bytes: ByteArray,
    fileName: String,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val context: AppCompatActivity = getKoin().get()
            val resolver = context.contentResolver
            val isScopedStorage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

            val values =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, MIME_PNG)
                    if (isScopedStorage) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                        // Marks the row incomplete so no gallery app indexes a half-written file.
                        // Cleared below once the bytes are on disk.
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

            val uri =
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false

            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: return@runCatching false

            if (isScopedStorage) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrElse { error ->
            // Below API 29 this insert needs WRITE_EXTERNAL_STORAGE to have been granted at
            // runtime, and nothing in the app asks for it — so a save on Android 8 or 9 lands
            // here rather than succeeding. Reported to the caller, never swallowed.
            Logger.e(TAG, "Could not save $fileName to the gallery: ${error.message}")
            false
        }
    }

actual suspend fun shareImage(
    bytes: ByteArray,
    fileName: String,
    chooserTitle: String,
    mimeType: String,
    contentUrl: String?,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val context: AppCompatActivity = getKoin().get()

            // cacheDir, which provider_paths.xml already exposes as `cache`. The gallery copy is a
            // separate, explicit action — sharing must not silently write to the user's photos.
            val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
            val pm = context.packageManager

            // Grant read URI permission to key story platforms
            listOf("com.facebook.katana", "com.facebook.orca", "com.instagram.android").forEach { pkg ->
                try {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Throwable) {
                }
            }

            // Target 1: Facebook Stories Intent
            val fbStoryIntent = Intent("com.facebook.stories.ADD_TO_STORY").apply {
                setDataAndType(uri, mimeType)
                putExtra("interactive_asset_uri", uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra("content_url", contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(FLAG_ACTIVITY_NEW_TASK)
            }

            // Target 2: Instagram Stories Intent
            val igStoryIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setDataAndType(uri, mimeType)
                putExtra("interactive_asset_uri", uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra("content_url", contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(FLAG_ACTIVITY_NEW_TASK)
            }

            // Base Send Intent for general chooser (WhatsApp, Telegram, etc.)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(FLAG_ACTIVITY_NEW_TASK)

                val initialIntents = mutableListOf<Intent>()
                if (fbStoryIntent.resolveActivity(pm) != null) {
                    initialIntents.add(fbStoryIntent)
                }
                if (igStoryIntent.resolveActivity(pm) != null) {
                    initialIntents.add(igStoryIntent)
                }
                if (initialIntents.isNotEmpty()) {
                    putExtra(Intent.EXTRA_INITIAL_INTENTS, initialIntents.toTypedArray())
                }
            }

            context.startActivity(chooser)
            true
        }.getOrElse { error ->
            Logger.e(TAG, "Could not share $fileName: ${error.message}")
            false
        }
    }

actual suspend fun shareVideo(
    videoBytes: ByteArray,
    fileName: String,
    chooserTitle: String,
    contentUrl: String?,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val context: AppCompatActivity = getKoin().get()
            val dir = File(context.cacheDir, "shared_videos").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeBytes(videoBytes)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
            val pm = context.packageManager

            listOf("com.facebook.katana", "com.facebook.orca", "com.instagram.android").forEach { pkg ->
                try {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Throwable) {
                }
            }

            // Facebook Stories for video
            val fbStoryIntent = Intent("com.facebook.stories.ADD_TO_STORY").apply {
                setDataAndType(uri, "video/mp4")
                putExtra("interactive_asset_uri", uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra("content_url", contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(FLAG_ACTIVITY_NEW_TASK)
            }

            // Instagram Stories for video
            val igStoryIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setDataAndType(uri, "video/mp4")
                putExtra("interactive_asset_uri", uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra("content_url", contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(FLAG_ACTIVITY_NEW_TASK)
            }

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!contentUrl.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, contentUrl)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(FLAG_ACTIVITY_NEW_TASK)
                val initialIntents = mutableListOf<Intent>()
                if (fbStoryIntent.resolveActivity(pm) != null) {
                    initialIntents.add(fbStoryIntent)
                }
                if (igStoryIntent.resolveActivity(pm) != null) {
                    initialIntents.add(igStoryIntent)
                }
                if (initialIntents.isNotEmpty()) {
                    putExtra(Intent.EXTRA_INITIAL_INTENTS, initialIntents.toTypedArray())
                }
            }

            context.startActivity(chooser)
            true
        }.getOrElse { error ->
            Logger.e(TAG, "Could not share video $fileName: ${error.message}")
            false
        }
    }

actual suspend fun generateAndShareStoryVideo(
    cardImageBytes: ByteArray,
    videoId: String,
    startPositionMs: Long,
    fileName: String,
    chooserTitle: String,
    contentUrl: String?,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val context: AppCompatActivity = getKoin().get()
            val dir = File(context.cacheDir, "shared_videos").apply { mkdirs() }
            val outFile = File(dir, fileName)
            if (outFile.exists()) outFile.delete()

            val bitmap = BitmapFactory.decodeByteArray(cardImageBytes, 0, cardImageBytes.size)
                ?: return@withContext false

            // Try to resolve audio URL for the current song
            val streamRepository: StreamRepository? = runCatching { getKoin().get<StreamRepository>() }.getOrNull()
            val dataStoreManager: DataStoreManager? = runCatching { getKoin().get<DataStoreManager>() }.getOrNull()
            val audioUrl = streamRepository?.let { repo ->
                repo.getNewFormat(videoId).firstOrNull()?.audioUrl
                    ?: dataStoreManager?.let { dsm ->
                        repo.getStream(dsm, videoId, isDownloading = false, isVideo = false).firstOrNull()
                    }
            }

            val audioExtractor = MediaExtractor()
            var audioTrackIndexInExtractor = -1
            var audioFormat: MediaFormat? = null
            if (!audioUrl.isNullOrBlank()) {
                runCatching {
                    audioExtractor.setDataSource(audioUrl)
                    for (i in 0 until audioExtractor.trackCount) {
                        val fmt = audioExtractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                        if (mime.startsWith("audio/mp4a")) {
                            audioTrackIndexInExtractor = i
                            audioFormat = fmt
                            audioExtractor.selectTrack(i)
                            break
                        }
                    }
                }.onFailure {
                    Logger.w(TAG, "Audio extractor failed for $videoId: ${it.message}")
                }
            }

            val width = 720
            val height = 1280
            val fps = 30
            val durationSec = 12
            val totalFrames = fps * durationSec
            val frameDurationUs = 1_000_000L / fps

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndexInMuxer = -1
            var muxerStarted = false

            val bufferInfo = MediaCodec.BufferInfo()
            val dstRect = Rect(0, 0, width, height)

            try {
                for (frameIndex in 0 until totalFrames) {
                    val canvas = inputSurface.lockCanvas(null)
                    canvas.drawBitmap(bitmap, null, dstRect, null)
                    inputSurface.unlockCanvasAndPost(canvas)

                    // Drain encoder
                    while (true) {
                        val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 0)
                        if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                        if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                            if (audioFormat != null) {
                                audioTrackIndexInMuxer = muxer.addTrack(audioFormat!!)
                            }
                            muxer.start()
                            muxerStarted = true
                        } else if (outIdx >= 0) {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                bufferInfo.presentationTimeUs = frameIndex * frameDurationUs
                                muxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                        }
                    }
                }

                encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (outIdx >= 0) {
                        val encoded = encoder.getOutputBuffer(outIdx)
                        if (encoded != null && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }

                // Write 12 seconds of audio if available
                if (muxerStarted && audioTrackIndexInMuxer >= 0 && audioTrackIndexInExtractor >= 0) {
                    val startUs = startPositionMs.coerceAtLeast(0L) * 1000L
                    val endUs = startUs + durationSec * 1_000_000L
                    if (startUs > 0) {
                        audioExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    }
                    val audioBuf = ByteBuffer.allocate(512 * 1024)
                    val audioInfo = MediaCodec.BufferInfo()
                    while (true) {
                        val size = audioExtractor.readSampleData(audioBuf, 0)
                        if (size < 0) break
                        val sampleTime = audioExtractor.sampleTime
                        if (sampleTime > endUs) break
                        if (sampleTime >= startUs) {
                            audioInfo.set(0, size, sampleTime - startUs, audioExtractor.sampleFlags)
                            muxer.writeSampleData(audioTrackIndexInMuxer, audioBuf, audioInfo)
                        }
                        audioExtractor.advance()
                    }
                }
            } finally {
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                runCatching { inputSurface.release() }
                runCatching { audioExtractor.release() }
                if (muxerStarted) {
                    runCatching { muxer.stop() }
                }
                runCatching { muxer.release() }
                bitmap.recycle()
            }

            if (!outFile.exists() || outFile.length() == 0L) {
                return@withContext shareImage(
                    bytes = cardImageBytes,
                    fileName = fileName.replace(".mp4", ".png"),
                    chooserTitle = chooserTitle,
                    mimeType = MIME_PNG,
                    contentUrl = contentUrl,
                )
            }

            shareVideo(outFile.readBytes(), fileName, chooserTitle, contentUrl)
        }.getOrElse { error ->
            Logger.e(TAG, "Could not generate/share story video: ${error.message}")
            // Fallback to image share so the user is never left without a share sheet
            shareImage(
                bytes = cardImageBytes,
                fileName = fileName.replace(".mp4", ".png"),
                chooserTitle = chooserTitle,
                mimeType = MIME_PNG,
                contentUrl = contentUrl,
            )
        }
    }
