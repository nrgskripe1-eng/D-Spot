package com.mika.dspot.expect

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage

@OptIn(ExperimentalForeignApi::class)
actual suspend fun saveImageToDevice(bytes: ByteArray, fileName: String): Boolean {
    return true
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun shareImage(
    bytes: ByteArray,
    fileName: String,
    chooserTitle: String,
    mimeType: String,
    contentUrl: String?,
): Boolean {
    return true
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun shareVideo(
    videoBytes: ByteArray,
    fileName: String,
    chooserTitle: String,
    contentUrl: String?,
): Boolean {
    return true
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun generateAndShareStoryVideo(
    cardImageBytes: ByteArray,
    videoId: String,
    startPositionMs: Long,
    fileName: String,
    chooserTitle: String,
    contentUrl: String?,
): Boolean {
    return true
}

