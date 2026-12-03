package com.mika.dspot.expect

expect suspend fun shareWrappedStoryVideo(
    imagePngBytes: ByteArray,
    audioFilePath: String?,
    clipStartSeconds: Int,
    clipDurationSeconds: Int = 15,
    fileName: String,
): Boolean

