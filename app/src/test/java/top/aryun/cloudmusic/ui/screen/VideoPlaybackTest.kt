package top.aryun.cloudmusic.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoPlaybackTest {
    @Test
    fun swipeUsesDurationForShortClipsAndCapsLongVideos() {
        assertEquals(15_000L, videoSeekTarget(0L, 0.5f, 30_000L))
        assertEquals(240_000L, videoSeekTarget(300_000L, -0.5f, 3_600_000L))
    }

    @Test
    fun swipeStaysInsideSeekableRange() {
        assertEquals(0L, videoSeekTarget(500L, -1f, 50_000L))
        assertEquals(50_000L, videoSeekTarget(49_000L, 1f, 50_000L))
        assertEquals(0L, videoSeekTarget(20L, 0.5f, -1L))
    }

    @Test
    fun upscaleCapsAtDoubleSizeAndFullHdInEitherOrientation() {
        assertEquals(2f, videoScale(640, 360), 0f)
        assertEquals(1.5f, videoScale(1280, 720), 0f)
        assertEquals(1.5f, videoScale(720, 1280), 0f)
        assertEquals(1f, videoScale(1080, 1080), 0f)
        assertEquals(1f, videoScale(3840, 2160), 0f)
    }
}
