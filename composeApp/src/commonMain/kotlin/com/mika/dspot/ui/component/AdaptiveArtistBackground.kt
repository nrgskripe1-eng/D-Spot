package com.mika.dspot.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Full-bleed artist media viewport. The media child is measured at its natural aspect ratio,
 * scaled only as much as needed to cover the viewport, then positioned around a normalized
 * focal point. The viewport dimensions stay fixed while the media source/aspect ratio changes.
 */
@Composable
fun AdaptiveArtistBackground(
    modifier: Modifier = Modifier,
    sourceAspectRatio: Float,
    backgroundColor: Color,
    focalPoint: Offset = Offset(0.5f, 0.36f),
    content: @Composable BoxScope.(mediaModifier: Modifier) -> Unit,
) {
    BoxWithConstraints(
        modifier =
            modifier
                .clipToBounds()
                .background(backgroundColor),
    ) {
        val density = LocalDensity.current
        val frameWidth = with(density) { maxWidth.roundToPx() }
        val frameHeight = with(density) { maxHeight.roundToPx() }
        val frame =
            remember(frameWidth, frameHeight, sourceAspectRatio, focalPoint) {
                calculateArtistMediaFrame(frameWidth, frameHeight, sourceAspectRatio, focalPoint)
            }
        content(
            Modifier
                .adaptiveArtistMediaFrame(frame, sourceAspectRatio, focalPoint)
                .fillMaxSize(),
        )
    }
}

/**
 * Keep the child proportional and full-bleed, but bias the crop toward the artwork's focal point
 * instead of always cropping equally from the center. Focal point is normalized in source space.
 */
private fun Modifier.adaptiveArtistMediaFrame(
    cachedFrame: ArtistMediaFrame,
    sourceAspectRatio: Float,
    focalPoint: Offset,
): Modifier =
    layout { measurable, constraints ->
        val frameWidth = constraints.maxWidth
        val frameHeight = constraints.maxHeight
        if (frameWidth == Constraints.Infinity || frameHeight == Constraints.Infinity || frameWidth == 0 || frameHeight == 0) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }

        val frame =
            if (cachedFrame.frameWidth == frameWidth && cachedFrame.frameHeight == frameHeight) {
                cachedFrame
            } else {
                calculateArtistMediaFrame(frameWidth, frameHeight, sourceAspectRatio, focalPoint)
            }
        val child = measurable.measure(Constraints.fixed(frame.mediaWidth, frame.mediaHeight))

        layout(frameWidth, frameHeight) {
            child.place(frame.offsetX, frame.offsetY)
        }
    }

internal data class ArtistMediaFrame(
    val frameWidth: Int,
    val frameHeight: Int,
    val mediaWidth: Int,
    val mediaHeight: Int,
    val offsetX: Int,
    val offsetY: Int,
)

/** Pure geometry helper so aspect-ratio and focal positioning stay cheap and testable. */
internal fun calculateArtistMediaFrame(
    frameWidth: Int,
    frameHeight: Int,
    sourceAspectRatio: Float,
    focalPoint: Offset,
): ArtistMediaFrame {
    if (frameWidth <= 0 || frameHeight <= 0) return ArtistMediaFrame(frameWidth, frameHeight, frameWidth, frameHeight, 0, 0)

    val aspect = sourceAspectRatio.takeIf { it.isFinite() && it > 0f } ?: (16f / 9f)
    val focusX = focalPoint.x.coerceIn(0f, 1f)
    val focusY = focalPoint.y.coerceIn(0f, 1f)
    val scale = maxOf(frameWidth / aspect, frameHeight.toFloat())
    val mediaWidth = (aspect * scale).roundToInt().coerceAtLeast(frameWidth)
    val mediaHeight = scale.roundToInt().coerceAtLeast(frameHeight)
    val offsetX = (frameWidth * focusX - mediaWidth * focusX).roundToInt()
        .coerceIn(frameWidth - mediaWidth, 0)
    val offsetY = (frameHeight * focusY - mediaHeight * focusY).roundToInt()
        .coerceIn(frameHeight - mediaHeight, 0)
    return ArtistMediaFrame(frameWidth, frameHeight, mediaWidth, mediaHeight, offsetX, offsetY)
}
