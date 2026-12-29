package com.example

import com.example.data.model.extractYouTubeId
import com.example.data.model.formatTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MyTubeLogicTest {

    @Test
    fun extractYouTubeId_parsesAllSupportedFormats() {
        assertEquals("LXb3EKWsInQ", extractYouTubeId("LXb3EKWsInQ"))
        assertEquals("LXb3EKWsInQ", extractYouTubeId("https://www.youtube.com/watch?v=LXb3EKWsInQ&t=42s"))
        assertEquals("aqz-KE-bpKQ", extractYouTubeId("https://youtu.be/aqz-KE-bpKQ?si=abc"))
        assertEquals("jfKfPfyJRdk", extractYouTubeId("https://m.youtube.com/shorts/jfKfPfyJRdk"))
        assertEquals("jfKfPfyJRdk", extractYouTubeId("https://www.youtube.com/live/jfKfPfyJRdk?feature=share"))
        assertEquals("LXb3EKWsInQ", extractYouTubeId("https://www.youtube-nocookie.com/embed/LXb3EKWsInQ"))
        assertEquals("LXb3EKWsInQ", extractYouTubeId("Check this out https://youtu.be/LXb3EKWsInQ"))
        assertNull(extractYouTubeId("not-a-valid-youtube-link"))
        assertNull(extractYouTubeId(""))
    }

    @Test
    fun formatTime_formatsMinutesAndHours() {
        assertEquals("00:00", formatTime(0))
        assertEquals("01:05", formatTime(65))
        assertEquals("1:01:05", formatTime(3665))
        assertEquals("00:00", formatTime(-10))
    }
}
