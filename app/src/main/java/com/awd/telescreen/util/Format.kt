package com.awd.telescreen.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Logika murni (tanpa Android) supaya bisa diuji unit test. */
object Format {

    fun duration(seconds: Int): String {
        if (seconds <= 0) return "0:00"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun durationMs(ms: Long): String {
        if (ms <= 0) return "0:00"
        return duration((ms / 1000).toInt())
    }

    fun fileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return if (unit == 0) "$bytes B"
        else if (value >= 100) "%.0f %s".format(Locale.US, value, units[unit])
        else "%.1f %s".format(Locale.US, value, units[unit])
    }

    fun date(epochSeconds: Int, language: String): String {
        if (epochSeconds <= 0) return ""
        val locale = if (language == "en") Locale.ENGLISH else Locale("id", "ID")
        return SimpleDateFormat("d MMM yyyy", locale).format(Date(epochSeconds * 1000L))
    }

    fun resolution(width: Int, height: Int): String = when {
        width <= 0 || height <= 0 -> ""
        height >= 2160 -> "4K"
        height >= 1440 -> "1440p"
        height >= 1080 -> "1080p"
        height >= 720 -> "720p"
        height >= 480 -> "480p"
        height >= 360 -> "360p"
        else -> "${width}×${height}"
    }

    /**
     * Judul tampilan video: caption (baris pertama) bila ada, selain itu nama file
     * yang dibersihkan, selain itu fallback.
     */
    fun videoTitle(caption: String?, fileName: String?, fallback: String): String {
        val cap = caption?.trim().orEmpty()
        if (cap.isNotEmpty()) {
            val firstLine = cap.lineSequence().firstOrNull()?.trim().orEmpty()
            if (firstLine.isNotEmpty()) return truncate(firstLine, 120)
        }
        val name = fileName?.trim().orEmpty()
        if (name.isNotEmpty()) {
            val cleaned = name
                .substringBeforeLast('.', name)
                .replace('_', ' ')
                .replace('.', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isNotEmpty()) return truncate(cleaned, 120)
        }
        return fallback
    }

    fun truncate(text: String, maxLength: Int): String =
        if (text.length <= maxLength) text else text.take(maxLength - 1).trimEnd() + "…"

    fun percent(part: Long, total: Long): Int {
        if (total <= 0) return 0
        return ((part.coerceIn(0, total) * 100) / total).toInt()
    }
}

/**
 * Aritmetika jendela unduhan TDLib.
 *
 * TDLib hanya menyimpan satu jendela kontigu per file: byte yang tersedia
 * berurutan mulai dari [downloadOffset] sepanjang [downloadedPrefixSize].
 * Jadi posisi byte [position] bisa dibaca hanya bila berada di dalam
 * [downloadOffset, downloadOffset + downloadedPrefixSize).
 */
object StreamWindow {

    /** Ujung eksklusif byte yang sudah tersedia berurutan. */
    fun availableEnd(downloadOffset: Long, downloadedPrefixSize: Long): Long =
        downloadOffset + max(0L, downloadedPrefixSize)

    /** True bila byte pada [position] sudah ada di disk. */
    fun isAvailable(position: Long, downloadOffset: Long, downloadedPrefixSize: Long): Boolean =
        position >= downloadOffset && position < availableEnd(downloadOffset, downloadedPrefixSize)

    /** Jumlah byte yang bisa dibaca mulai [position] tanpa menunggu (0 bila belum tersedia). */
    fun readableBytes(position: Long, downloadOffset: Long, downloadedPrefixSize: Long): Long {
        if (!isAvailable(position, downloadOffset, downloadedPrefixSize)) return 0L
        return availableEnd(downloadOffset, downloadedPrefixSize) - position
    }

    /**
     * Apakah perlu meminta TDLib memindahkan jendela unduhan ke [position]?
     * Perlu bila posisi di luar jendela saat ini dan unduhan belum selesai,
     * atau bila posisi jauh di depan ujung prefix (seek jauh) sehingga menunggu
     * unduhan berurutan akan terlalu lama.
     */
    fun needsRedirect(
        position: Long,
        downloadOffset: Long,
        downloadedPrefixSize: Long,
        isDownloadingCompleted: Boolean,
        farSeekThresholdBytes: Long = 8L * 1024 * 1024
    ): Boolean {
        if (isDownloadingCompleted) return false
        if (position < downloadOffset) return true
        val end = availableEnd(downloadOffset, downloadedPrefixSize)
        if (position >= end && position - end > farSeekThresholdBytes) return true
        return false
    }

    /** Panjang baca yang aman: tidak melewati ujung file maupun byte yang tersedia. */
    fun readLength(position: Long, requested: Int, fileSize: Long, availableEnd: Long): Int {
        if (requested <= 0) return 0
        val byFile = if (fileSize > 0) fileSize - position else Long.MAX_VALUE
        val byAvailable = availableEnd - position
        val allowed = min(byFile, byAvailable)
        if (allowed <= 0) return 0
        return min(requested.toLong(), allowed).toInt()
    }

    /** Progres unduhan 0..100 berdasarkan total byte terunduh. */
    fun downloadPercent(downloadedSize: Long, fileSize: Long): Int =
        Format.percent(downloadedSize, fileSize)
}
