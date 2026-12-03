package com.mika.dspot.expect

import android.content.Intent
import androidx.core.content.FileProvider
import com.mika.dspot.PlatformContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual suspend fun shareWrappedStoryVideo(
    imagePngBytes: ByteArray,
    audioFilePath: String?,
    clipStartSeconds: Int,
    clipDurationSeconds: Int,
    fileName: String,
): Boolean =
    withContext(Dispatchers.IO) {
        val context = PlatformContext.get() ?: return@withContext false
        val cacheDir = File(context.cacheDir, "wrapped_stories").apply { mkdirs() }
        val outImage = File(cacheDir, "$fileName.png").apply { writeBytes(imagePngBytes) }

        val uri =
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outImage,
            )
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        context.startActivity(Intent.createChooser(intent, "Share to MyDay / Stories").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }

