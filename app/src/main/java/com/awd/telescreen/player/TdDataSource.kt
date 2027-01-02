package com.awd.telescreen.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.StreamWindow
import org.drinkless.tdlib.TdApi
import java.io.IOException
import java.io.RandomAccessFile

/**
 * DataSource Media3 yang men-streaming file Telegram lewat TDLib.
 *
 * TDLib tidak menyediakan baca byte-range; ia mengunduh file ke disk dan
 * melaporkan jendela kontigu yang tersedia (downloadOffset +
 * downloadedPrefixSize) lewat UpdateFile. DataSource ini:
 * - meminta unduhan mulai posisi yang dibutuhkan (seek jauh memindahkan jendela),
 * - menunggu sampai byte yang diminta tersedia di disk,
 * - membaca dari file lokal dan boleh mengembalikan lebih sedikit dari permintaan.
 *
 * Kode orisinal berdasarkan perilaku terdokumentasi TDLib.
 */
@UnstableApi
class TdDataSource(
    private val fileId: Int,
    private val expectedSize: Long,
    private val onDownloadProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
) : BaseDataSource(true) {

    private val lock = Object()

    @Volatile
    private var currentFile: TdApi.File? = TdManager.latestFile(fileId)

    @Volatile
    private var opened = false

    @Volatile
    private var closed = false

    private var unregister: (() -> Unit)? = null
    private var randomAccessFile: RandomAccessFile? = null
    private var openPath: String = ""
    private var position: Long = 0
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var uri: Uri? = null
    private var lastProgressReportMs: Long = 0
    private var lastRequestedOffset: Long = -1
    private var lastRequestMs: Long = 0

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        position = dataSpec.position
        transferInitializing(dataSpec)

        unregister = TdManager.registerFileListener(fileId) { file ->
            currentFile = file
            reportProgress(file)
            synchronized(lock) { lock.notifyAll() }
        }
        // Minta keadaan file terbaru + mulai unduhan dari posisi yang dibutuhkan.
        Thread {
            runCatching {
                kotlinx.coroutines.runBlocking { TdManager.getFile(fileId) }
            }
        }.start()
        ensureDownloadFrom(position, force = true)

        // Tunggu sampai ada byte yang bisa dibaca (atau EOF) sebelum menjawab
        // panjang, supaya extractor tidak gagal karena file belum ada.
        val deadline = System.currentTimeMillis() + OPEN_TIMEOUT_MS
        synchronized(lock) {
            while (true) {
                val file = currentFile
                val size = fileSize(file)
                if (size > 0 && position >= size) {
                    bytesRemaining = 0
                    break
                }
                if (readableNow() > 0) break
                if (closed) throw IOException("DataSource ditutup")
                if (System.currentTimeMillis() > deadline) {
                    unregister?.invoke(); unregister = null
                    throw IOException(
                        "Timeout menunggu unduhan Telegram mulai (file $fileId). " +
                            "Periksa koneksi internet."
                    )
                }
                ensureDownloadFrom(position, force = false)
                lock.wait(250)
            }
        }

        val size = fileSize(currentFile)
        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            size > 0 -> size - position
            else -> C.LENGTH_UNSET.toLong()
        }
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = readInternal(buffer, offset, length, 0)

    private fun readInternal(buffer: ByteArray, offset: Int, length: Int, depth: Int): Int {
        if (depth > 60) throw IOException("Jendela unduhan Telegram tidak stabil. Coba lagi.")
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val deadline = System.currentTimeMillis() + READ_TIMEOUT_MS
        var lastAvailableEnd = -1L
        var lastProgressAt = System.currentTimeMillis()
        synchronized(lock) {
            while (true) {
                if (closed) throw IOException("DataSource ditutup")
                val file = currentFile
                val size = fileSize(file)
                if (size > 0 && position >= size) return C.RESULT_END_OF_INPUT
                val readable = readableNow()
                if (readable > 0) break
                val availableEnd = availableEnd(file)
                if (availableEnd != lastAvailableEnd) {
                    lastAvailableEnd = availableEnd
                    lastProgressAt = System.currentTimeMillis()
                }
                val now = System.currentTimeMillis()
                if (now > deadline || now - lastProgressAt > STALL_TIMEOUT_MS) {
                    throw IOException(
                        "Unduhan Telegram terhenti di posisi $position. " +
                            "Periksa koneksi internet lalu coba lagi."
                    )
                }
                ensureDownloadFrom(position, force = false)
                lock.wait(200)
            }
        }

        val file = currentFile ?: throw IOException("File Telegram belum tersedia")
        val path = file.local?.path ?: ""
        if (path.isEmpty()) throw IOException("Path file lokal Telegram kosong")
        if (randomAccessFile == null || openPath != path) {
            runCatching { randomAccessFile?.close() }
            randomAccessFile = RandomAccessFile(path, "r")
            openPath = path
        }
        val raf = randomAccessFile!!
        val size = fileSize(file)
        val toRead = StreamWindow.readLength(
            position = position,
            requested = if (bytesRemaining == C.LENGTH_UNSET.toLong()) length
            else minOf(length.toLong(), bytesRemaining).toInt(),
            fileSize = size,
            availableEnd = availableEnd(file)
        )
        if (toRead <= 0) {
            // Jendela bergeser di antara pemeriksaan dan baca: minta baca ulang.
            return readInternal(buffer, offset, length, depth + 1)
        }
        raf.seek(position)
        val read = raf.read(buffer, offset, toRead)
        if (read == -1) {
            // Byte dijanjikan tersedia tetapi belum ter-flush ke disk: tunggu sebentar.
            Thread.sleep(120)
            return readInternal(buffer, offset, length, depth + 1)
        }
        position += read
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        closed = true
        synchronized(lock) { lock.notifyAll() }
        if (opened) {
            opened = false
            transferEnded()
        }
        unregister?.invoke()
        unregister = null
        runCatching { randomAccessFile?.close() }
        randomAccessFile = null
        openPath = ""
        uri = null
    }

    // ----------------------------------------------------------------- helper
    private fun fileSize(file: TdApi.File?): Long {
        if (file != null) {
            if (file.size > 0) return file.size
            if (file.expectedSize > 0) return file.expectedSize
        }
        return expectedSize
    }

    private fun availableEnd(file: TdApi.File?): Long {
        val local = file?.local ?: return 0
        if (local.isDownloadingCompleted) {
            val size = fileSize(file)
            return if (size > 0) size else Long.MAX_VALUE / 4
        }
        return StreamWindow.availableEnd(local.downloadOffset, local.downloadedPrefixSize)
    }

    private fun readableNow(): Long {
        val file = currentFile ?: return 0
        val local = file.local ?: return 0
        if (local.path.isNullOrEmpty()) return 0
        if (local.isDownloadingCompleted) {
            val size = fileSize(file)
            return if (size > 0) maxOf(0, size - position) else 1
        }
        return StreamWindow.readableBytes(
            position, local.downloadOffset, local.downloadedPrefixSize
        )
    }

    private fun ensureDownloadFrom(pos: Long, force: Boolean) {
        val file = currentFile
        val local = file?.local
        val needs = when {
            local == null -> true
            local.isDownloadingCompleted -> false
            force && !local.isDownloadingActive -> true
            else -> StreamWindow.needsRedirect(
                position = pos,
                downloadOffset = local.downloadOffset,
                downloadedPrefixSize = local.downloadedPrefixSize,
                isDownloadingCompleted = local.isDownloadingCompleted
            ) || (!local.isDownloadingActive &&
                !StreamWindow.isAvailable(pos, local.downloadOffset, local.downloadedPrefixSize))
        }
        if (!needs) return
        // Hindari spam, tetapi izinkan coba lagi bila permintaan lama
        // gagal/berhenti (lebih dari 5 detik) agar tidak macet selamanya.
        val now = System.currentTimeMillis()
        if (!force && lastRequestedOffset == pos && now - lastRequestMs < 5_000) return
        lastRequestedOffset = pos
        lastRequestMs = now
        // Streaming hanya mengunduh jendela 48 MB ke depan, bukan seluruh
        // file, agar keluar di tengah tidak menghabiskan bandwidth/cache.
        TdManager.requestDownload(fileId, pos, priority = 32, limit = 48L * 1024 * 1024)
    }

    private fun reportProgress(file: TdApi.File) {
        val now = System.currentTimeMillis()
        if (now - lastProgressReportMs < 400) return
        lastProgressReportMs = now
        val local = file.local ?: return
        onDownloadProgress(local.downloadedSize, fileSize(file))
    }

    companion object {
        private const val OPEN_TIMEOUT_MS = 45_000L
        private const val READ_TIMEOUT_MS = 120_000L
        private const val STALL_TIMEOUT_MS = 60_000L
    }
}

@UnstableApi
class TdDataSourceFactory(
    private val fileId: Int,
    private val expectedSize: Long,
    private val onDownloadProgress: (Long, Long) -> Unit = { _, _ -> }
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        TdDataSource(fileId, expectedSize, onDownloadProgress)
}
