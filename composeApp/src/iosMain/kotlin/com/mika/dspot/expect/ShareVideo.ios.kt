package com.mika.dspot.expect

actual suspend fun shareWrappedStoryVideo(
    imagePngBytes: ByteArray,
    audioFilePath: String?,
    clipStartSeconds: Int,
    clipDurationSeconds: Int,
    fileName: String,
): Boolean = false

