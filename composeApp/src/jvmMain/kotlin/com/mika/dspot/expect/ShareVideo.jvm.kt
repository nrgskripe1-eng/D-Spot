package com.mika.dspot.expect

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
        val outDir = File(System.getProperty("user.home"), "Pictures/D-Spot").apply { mkdirs() }
        File(outDir, "$fileName.png").writeBytes(imagePngBytes)
        true
    }

