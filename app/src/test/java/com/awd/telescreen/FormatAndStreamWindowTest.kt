package com.awd.telescreen

import com.awd.telescreen.util.Format
import com.awd.telescreen.util.StreamWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatAndStreamWindowTest {

    @Test
    fun duration_formats() {
        assertEquals("0:00", Format.duration(0))
        assertEquals("0:09", Format.duration(9))
        assertEquals("1:05", Format.duration(65))
        assertEquals("1:01:01", Format.duration(3661))
        assertEquals("2:00:00", Format.duration(7200))
    }

    @Test
    fun fileSize_formats() {
        assertEquals("0 B", Format.fileSize(0))
        assertEquals("512 B", Format.fileSize(512))
        assertEquals("1.0 KB", Format.fileSize(1024))
        assertEquals("1.5 MB", Format.fileSize(1536 * 1024))
        assertEquals("2.0 GB", Format.fileSize(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun resolution_labels() {
        assertEquals("4K", Format.resolution(3840, 2160))
        assertEquals("1080p", Format.resolution(1920, 1080))
        assertEquals("720p", Format.resolution(1280, 720))
        assertEquals("", Format.resolution(0, 0))
    }

    @Test
    fun videoTitle_prefersCaptionFirstLine() {
        assertEquals(
            "Episode 3 - Judul",
            Format.videoTitle("Episode 3 - Judul\nDeskripsi panjang", "file.mp4", "Video")
        )
    }

    @Test
    fun videoTitle_cleansFileName() {
        assertEquals(
            "My Movie 2024 1080p",
            Format.videoTitle("", "My_Movie.2024.1080p.mkv", "Video")
        )
        assertEquals("Video", Format.videoTitle(null, null, "Video"))
        assertEquals("Video", Format.videoTitle("  ", "  ", "Video"))
    }

    @Test
    fun streamWindow_availability() {
        // Jendela [1000, 6000)
        assertEquals(6000, StreamWindow.availableEnd(1000, 5000))
        assertTrue(StreamWindow.isAvailable(1000, 1000, 5000))
        assertTrue(StreamWindow.isAvailable(5999, 1000, 5000))
        assertFalse(StreamWindow.isAvailable(6000, 1000, 5000))
        assertFalse(StreamWindow.isAvailable(999, 1000, 5000))
        assertEquals(4000, StreamWindow.readableBytes(2000, 1000, 5000))
        assertEquals(0, StreamWindow.readableBytes(7000, 1000, 5000))
    }

    @Test
    fun streamWindow_redirectDecisions() {
        // Seek mundur sebelum jendela: pindahkan.
        assertTrue(
            StreamWindow.needsRedirect(
                position = 0, downloadOffset = 10_000, downloadedPrefixSize = 5_000,
                isDownloadingCompleted = false
            )
        )
        // Seek sedikit di depan ujung prefix: tunggu saja.
        assertFalse(
            StreamWindow.needsRedirect(
                position = 16_000, downloadOffset = 10_000, downloadedPrefixSize = 5_000,
                isDownloadingCompleted = false
            )
        )
        // Seek jauh di depan: pindahkan jendela.
        assertTrue(
            StreamWindow.needsRedirect(
                position = 100_000_000, downloadOffset = 0, downloadedPrefixSize = 1_000_000,
                isDownloadingCompleted = false
            )
        )
        // Sudah selesai diunduh: tidak pernah pindahkan.
        assertFalse(
            StreamWindow.needsRedirect(
                position = 0, downloadOffset = 10_000, downloadedPrefixSize = 5_000,
                isDownloadingCompleted = true
            )
        )
    }

    @Test
    fun streamWindow_readLength() {
        // Dibatasi byte tersedia.
        assertEquals(500, StreamWindow.readLength(1000, 4096, 10_000, 1500))
        // Dibatasi ujung file.
        assertEquals(100, StreamWindow.readLength(9900, 4096, 10_000, 20_000))
        // Belum tersedia.
        assertEquals(0, StreamWindow.readLength(5000, 4096, 10_000, 4000))
        // Ukuran file belum diketahui: dibatasi ketersediaan saja.
        assertEquals(4096, StreamWindow.readLength(0, 4096, 0, 100_000))
    }

    @Test
    fun percent_clamps() {
        assertEquals(0, Format.percent(0, 100))
        assertEquals(50, Format.percent(50, 100))
        assertEquals(100, Format.percent(150, 100))
        assertEquals(0, Format.percent(10, 0))
        assertEquals(25, StreamWindow.downloadPercent(25, 100))
    }
}
