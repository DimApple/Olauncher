package app.olauncher.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProFeaturesTest {

    @Test
    fun `folder package helpers round trip id`() {
        val id = "abc-123-xyz"
        val pkg = Folder.makePackage(id)
        assertTrue(Folder.isFolderPackage(pkg))
        assertEquals(id, Folder.folderId(pkg))
        assertFalse(Folder.isFolderPackage("com.example.app"))
        assertFalse(Folder.isFolderPackage(null))
    }

    @Test
    fun `weather wmo codes describe conditions accurately`() {
        assertEquals("Clear", WeatherRepository.describeWmoCode(0))
        assertEquals("Partly cloudy", WeatherRepository.describeWmoCode(2))
        assertEquals("Cloudy", WeatherRepository.describeWmoCode(3))
        assertEquals("Fog", WeatherRepository.describeWmoCode(45))
        assertEquals("Drizzle", WeatherRepository.describeWmoCode(53))
        assertEquals("Rain", WeatherRepository.describeWmoCode(61))
        assertEquals("Snow", WeatherRepository.describeWmoCode(73))
        assertEquals("Showers", WeatherRepository.describeWmoCode(81))
        assertEquals("Snow showers", WeatherRepository.describeWmoCode(85))
        assertEquals("Storm", WeatherRepository.describeWmoCode(95))
        assertEquals("", WeatherRepository.describeWmoCode(999))
    }

    @Test
    fun `weather formatter handles celsius fahrenheit rounding and unknown code`() {
        assertEquals("18°C · Cloudy", WeatherRepository.formatWeather(18.4, 3, fahrenheit = false))
        assertEquals("65°F · Clear", WeatherRepository.formatWeather(64.6, 0, fahrenheit = true))
        assertEquals("-2°C", WeatherRepository.formatWeather(-2.1, 999, fahrenheit = false))
    }

    @Test
    fun `short video detector matches youtube shorts and instagram reels only`() {
        assertTrue(
            ShortVideoBlocker.isShortVideoViewId(
                "com.google.android.youtube",
                "com.google.android.youtube:id/reel_recycler"
            )
        )
        assertTrue(
            ShortVideoBlocker.isShortVideoViewId(
                "app.revanced.android.youtube",
                "app.revanced.android.youtube:id/shorts_player_container"
            )
        )
        assertTrue(
            ShortVideoBlocker.isShortVideoViewId(
                "com.instagram.android",
                "com.instagram.android:id/clips_viewer_view_pager"
            )
        )
        assertFalse(
            ShortVideoBlocker.isShortVideoViewId(
                "com.google.android.youtube",
                "com.google.android.youtube:id/watch_player"
            )
        )
        assertFalse(
            ShortVideoBlocker.isShortVideoViewId(
                "com.instagram.android",
                "com.instagram.android:id/row_feed_photo_imageview"
            )
        )
        assertFalse(
            ShortVideoBlocker.isShortVideoViewId(
                "com.example.other",
                "com.example.other:id/reel_recycler"
            )
        )
    }
}
