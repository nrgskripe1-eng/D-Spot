package com.mika.dspot.ui.component

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdaptiveArtistBackgroundTest {
    @Test
    fun taylorSwiftWideArtworkKeepsFaceFocalPointInFrame() {
        // Wide static artist banner in a compact desktop hero.
        val frame = calculateArtistMediaFrame(1920, 440, 2.4f, Offset(0.5f, 0.36f))

        assertEquals(1920, frame.mediaWidth)
        assertTrue(frame.mediaHeight >= 440)
        assertTrue(frame.offsetY in (440 - frame.mediaHeight)..0)
        assertEquals(0, frame.offsetX)
        assertTrue(kotlin.math.abs(frame.mediaHeight * 0.36f + frame.offsetY - 440 * 0.36f) <= 1f)
    }

    @Test
    fun katyPerryAnimatedVideoUsesMeasuredAspectWithoutChangingHeroBounds() {
        // 16:9 video in the same viewport; the layout frame remains 1920x440.
        val frame = calculateArtistMediaFrame(1920, 440, 16f / 9f, Offset(0.5f, 0.36f))

        assertTrue(frame.mediaWidth >= 1920)
        assertTrue(frame.mediaHeight >= 440)
        assertTrue(frame.offsetX in (1920 - frame.mediaWidth)..0)
        assertTrue(frame.offsetY in (440 - frame.mediaHeight)..0)
        assertTrue(frame.mediaWidth.toFloat() / frame.mediaHeight in 1.77f..1.79f)
    }

    @Test
    fun focalPointMovesTheCropWhileStayingInsideTheViewport() {
        val centered = calculateArtistMediaFrame(1600, 400, 1f, Offset(0.5f, 0.5f))
        val upperSubject = calculateArtistMediaFrame(1600, 400, 1f, Offset(0.5f, 0.36f))

        assertTrue(upperSubject.offsetY > centered.offsetY)
        assertTrue(upperSubject.offsetY in (400 - upperSubject.mediaHeight)..0)
    }
}
