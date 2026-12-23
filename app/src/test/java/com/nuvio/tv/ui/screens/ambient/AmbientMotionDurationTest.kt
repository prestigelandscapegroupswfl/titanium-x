package com.nuvio.tv.ui.screens.ambient

import org.junit.Assert.assertEquals
import org.junit.Test

class AmbientMotionDurationTest {
    @Test
    fun `lasts as long as the slide at any animation speed`() {
        // Fades take 2700 ms at full speed, waits always 10250 ms.
        for (scale in listOf(0.5f, 1f, 2f)) {
            assertEquals(10_250f + 2_700f * scale, ambientMotionDurationMs(scale) * scale, 2f)
        }
    }

    @Test
    fun `animations switched off still give a valid length`() = assertEquals(12_950, ambientMotionDurationMs(0f))
}
