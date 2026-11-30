package com.shunyx.os.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemControlModelsTest {

    @Test
    fun brightnessAndVolumePercentages_clampAndComputeCorrectly() {
        val b0 = BrightnessState(currentValue = 0, maxValue = 255)
        val bHalf = BrightnessState(currentValue = 128, maxValue = 255)
        val bFull = BrightnessState(currentValue = 255, maxValue = 255)

        assertEquals(0, b0.percent)
        assertEquals(50, bHalf.percent)
        assertEquals(100, bFull.percent)

        val v0 = VolumeState(mediaCurrent = 0, mediaMax = 15, isMuted = true)
        val vMax = VolumeState(mediaCurrent = 15, mediaMax = 15, isMuted = false)
        val vZeroMax = VolumeState(mediaCurrent = 0, mediaMax = 0, isMuted = true)

        assertEquals(0, v0.mediaPercent)
        assertEquals(100, vMax.mediaPercent)
        assertEquals(0, vZeroMax.mediaPercent)
    }
}
