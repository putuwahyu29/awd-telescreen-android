package com.awd.telescreen.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Penyimpanan lokal sederhana (tanpa server): kredensial API milik pengguna,
 * bahasa/tema, favorit, watchlist, riwayat, posisi menonton, unduhan,
 * chat tersembunyi + PIN, dan statistik tontonan.
 */
class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("awd_telescreen_prefs", Context.MODE_PRIVATE)

    // ---- Kredensial ----
    var apiId: Int
        get() = sp.getInt(KEY_API_ID, 0)
        set(value) = sp.edit().putInt(KEY_API_ID, value).apply()

    /**
     * api_hash disimpan terenkripsi AES-GCM dengan kunci Android Keystore
     * (tidak pernah plaintext). Nilai lama plaintext dari v0.1 dimigrasikan
     * saat pertama dibaca. Bila enkripsi gagal, nilai tidak disimpan sama
     * sekali (fail-closed) daripada jatuh ke plaintext.
     */
    var apiHash: String
        get() {
            val raw = sp.getString(KEY_API_HASH, "").orEmpty()
            if (raw.isEmpty()) return ""
            if (!raw.startsWith(ENC_PREFIX)) {
                // Migrasi plaintext v0.1 -> terenkripsi.
                encryptSecret(raw)?.let { sp.edit().putString(KEY_API_HASH, it).apply() }
                return raw
            }
            return decryptSecret(raw) ?: ""
        }
        set(value) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) {
                sp.edit().remove(KEY_API_HASH).apply()
            } else {
                val encrypted = encryptSecret(trimmed)
                if (encrypted != null) sp.edit().putString(KEY_API_HASH, encrypted).apply()
                else sp.edit().remove(KEY_API_HASH).apply()
            }
        }

    val hasCredentials: Boolean get() = apiId > 0 && apiHash.length >= 16

    /**
     * Simpan kredensial secara sinkron (commit) dan verifikasi hasil
     * dekripsinya. Mengembalikan false bila enkripsi/penyimpanan gagal,
     * agar layar setup menampilkan error, bukan diam-diam balik halaman.
     */
    fun saveCredentials(apiId: Int, apiHash: String): Boolean {
        val normalized = CredentialsGate.normalizeApiHash(apiHash)
        if (!CredentialsGate.isValid(apiId, normalized)) return false
        val encrypted = encryptSecret(normalized) ?: return false
        val committed = sp.edit()
            .putInt(KEY_API_ID, apiId)
            .putString(KEY_API_HASH, encrypted)
            .commit()
        return committed && this.apiId == apiId && this.apiHash == normalized
    }

    private fun secretKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                            KEYSTORE_ALIAS,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                        )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256)
                            .build()
                    )
                }.generateKey()
    }.getOrNull()

    private fun encryptSecret(plain: String): String? = runCatching {
        val key = secretKey() ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val payload = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        ENC_PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }.getOrNull()

    private fun decryptSecret(stored: String): String? = runCatching {
        val key = secretKey() ?: return null
        val payload = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
        if (payload.size <= 12) return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE, key,
            GCMParameterSpec(128, payload.copyOfRange(0, 12))
        )
        String(cipher.doFinal(payload.copyOfRange(12, payload.size)), Charsets.UTF_8)
    }.getOrNull()

    // ---- Tampilan & perilaku ----
    var language: String
        get() = sp.getString(KEY_LANGUAGE, "id").orEmpty().ifBlank { "id" }
        set(value) = sp.edit().putString(KEY_LANGUAGE, value).apply()

    /** "dark" | "light" | "system" (TV selalu gelap sinematik). */
    var themeMode: String
        get() = sp.getString(KEY_THEME, "dark").orEmpty().ifBlank { "dark" }
        set(value) = sp.edit().putString(KEY_THEME, value).apply()

    /** Lebar minimum kartu poster (dp) untuk grid. */
    var gridCardDp: Int
        get() = sp.getInt(KEY_GRID, 168)
        set(value) = sp.edit().putInt(KEY_GRID, value).apply()

    var dataSaver: Boolean
        get() = sp.getBoolean(KEY_DATA_SAVER, false)
        set(value) = sp.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    var autoplayNext: Boolean
        get() = sp.getBoolean(KEY_AUTOPLAY, true)
        set(value) = sp.edit().putBoolean(KEY_AUTOPLAY, value).apply()

    /** Batas cache MB; 0 = tanpa batas. */
    var cacheLimitMb: Int
        get() = sp.getInt(KEY_CACHE_LIMIT, 2048)
        set(value) = sp.edit().putInt(KEY_CACHE_LIMIT, value).apply()

    /** Filter sumber beranda terakhir: "channels" | "groups" | "private" | "favorites". */
    var homeSourceFilter: String
        get() = sp.getString(KEY_HOME_FILTER, "channels").orEmpty().ifBlank { "channels" }
        set(value) = sp.edit().putString(KEY_HOME_FILTER, value).apply()

    var defaultSpeed: Float
        get() = sp.getFloat(KEY_SPEED, 1f)
        set(value) = sp.edit().putFloat(KEY_SPEED, value).apply()

    // ---- Favorit chat & chat tersembunyi ----
    fun favoriteChatIds(): Set<Long> = longSet(KEY_FAVORITES)
    fun setFavorite(chatId: Long, favorite: Boolean) = toggleLong(KEY_FAVORITES, chatId, favorite)

    fun hiddenChatIds(): Set<Long> = longSet(KEY_HIDDEN)
    fun setHidden(chatId: Long, hidden: Boolean) = toggleLong(KEY_HIDDEN, chatId, hidden)

    private fun longSet(key: String): Set<Long> =
        sp.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun toggleLong(key: String, id: Long, on: Boolean) {
        val current = longSet(key).toMutableSet()
        if (on) current.add(id) else current.remove(id)
        sp.edit().putStringSet(key, current.map { it.toString() }.toSet()).apply()
    }

    // ---- PIN aplikasi (hash, bukan PIN asli) ----
    val hasPin: Boolean get() = sp.getString(KEY_PIN_HASH, "").orEmpty().isNotEmpty()

    fun setPin(pin: String?) {
        if (pin.isNullOrBlank()) sp.edit().remove(KEY_PIN_HASH).apply()
        else sp.edit().putString(KEY_PIN_HASH, hashPin(pin)).apply()
    }

    fun checkPin(pin: String): Boolean =
        hasPin && sp.getString(KEY_PIN_HASH, "") == hashPin(pin)

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("awd-telescreen:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // ---- Daftar video tersimpan (favorit / watchlist / riwayat / unduhan) ----
    fun favoriteVideos(): List<VideoItem> = videoList(KEY_FAV_VIDEOS)
    fun watchlist(): List<VideoItem> = videoList(KEY_WATCHLIST)
    fun history(): List<VideoItem> = videoList(KEY_HISTORY)

    fun isFavoriteVideo(key: String): Boolean = favoriteVideos().any { it.key == key }
    fun isInWatchlist(key: String): Boolean = watchlist().any { it.key == key }

    fun toggleFavoriteVideo(video: VideoItem): Boolean =
        toggleVideo(KEY_FAV_VIDEOS, video, MAX_LIST)

    fun toggleWatchlist(video: VideoItem): Boolean =
        toggleVideo(KEY_WATCHLIST, video, MAX_LIST)

    fun addHistory(video: VideoItem) {
        val list = history().filterNot { it.key == video.key }.toMutableList()
        list.add(0, video)
        writeVideoList(KEY_HISTORY, list.take(MAX_HISTORY))
    }

    fun clearHistory() = sp.edit().remove(KEY_HISTORY).apply()

    fun clearProgress() = sp.edit().remove(KEY_PROGRESS).apply()

    private fun toggleVideo(key: String, video: VideoItem, max: Int): Boolean {
        val list = videoList(key).toMutableList()
        val exists = list.any { it.key == video.key }
        if (exists) list.removeAll { it.key == video.key } else list.add(0, video)
        writeVideoList(key, list.take(max))
        return !exists
    }

    // ---- Sudah ditonton ----
    fun watchedKeys(): Set<String> =
        sp.getStringSet(KEY_WATCHED, emptySet()).orEmpty().toSet()

    fun markWatched(key: String) {
        val current = watchedKeys().toMutableSet()
        if (current.add(key)) {
            sp.edit().putStringSet(KEY_WATCHED, current).apply()
            sp.edit().putInt(KEY_STAT_VIDEOS, statVideosWatched + 1).apply()
        }
    }

    fun isWatched(key: String): Boolean = watchedKeys().contains(key)

    // ---- Statistik ----
    val statVideosWatched: Int get() = sp.getInt(KEY_STAT_VIDEOS, 0)
    val statWatchedMs: Long get() = sp.getLong(KEY_STAT_MS, 0)

    fun addWatchedMs(ms: Long) {
        if (ms > 0) sp.edit().putLong(KEY_STAT_MS, statWatchedMs + ms).apply()
    }

    // ---- Unduhan ----
    fun downloads(): List<DownloadEntry> {
        val raw = sp.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val video = videoFromJson(o.optJSONObject("video") ?: continue) ?: continue
                    add(
                        DownloadEntry(
                            video = video,
                            status = runCatching {
                                DownloadStatus.valueOf(o.optString("status", "QUEUED"))
                            }.getOrDefault(DownloadStatus.QUEUED),
                            downloadedBytes = o.optLong("downloadedBytes"),
                            localPath = o.optString("localPath")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveDownloads(list: List<DownloadEntry>) {
        val array = JSONArray()
        for (d in list) {
            array.put(
                JSONObject()
                    .put("video", videoToJson(d.video))
                    .put("status", d.status.name)
                    .put("downloadedBytes", d.downloadedBytes)
                    .put("localPath", d.localPath)
            )
        }
        sp.edit().putString(KEY_DOWNLOADS, array.toString()).apply()
    }

    // ---- Preferensi pemutar per video ----
    fun playerPrefs(key: String): PlayerPrefs {
        val raw = sp.getString(KEY_PLAYER_PREFS, null) ?: return PlayerPrefs(speed = defaultSpeed)
        return try {
            val o = JSONObject(raw).optJSONObject(key)
                ?: return PlayerPrefs(speed = defaultSpeed)
            PlayerPrefs(
                speed = o.optDouble("speed", defaultSpeed.toDouble()).toFloat(),
                audioLanguage = o.optString("audio"),
                subtitleLanguage = o.optString("subtitle"),
                subtitlesOff = o.optBoolean("subtitlesOff", false)
            )
        } catch (e: Exception) {
            PlayerPrefs(speed = defaultSpeed)
        }
    }

    fun savePlayerPrefs(key: String, prefs: PlayerPrefs) {
        val root = try {
            JSONObject(sp.getString(KEY_PLAYER_PREFS, "{}") ?: "{}")
        } catch (e: Exception) {
            JSONObject()
        }
        root.put(
            key,
            JSONObject()
                .put("speed", prefs.speed.toDouble())
                .put("audio", prefs.audioLanguage)
                .put("subtitle", prefs.subtitleLanguage)
                .put("subtitlesOff", prefs.subtitlesOff)
        )
        sp.edit().putString(KEY_PLAYER_PREFS, root.toString()).apply()
    }

    // ---- Lanjut menonton ----
    fun watchProgressList(): List<WatchProgress> {
        val raw = sp.getString(KEY_PROGRESS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    add(
                        WatchProgress(
                            chatId = o.optLong("chatId"),
                            messageId = o.optLong("messageId"),
                            chatTitle = o.optString("chatTitle"),
                            title = o.optString("title"),
                            fileId = o.optInt("fileId"),
                            durationSeconds = o.optInt("durationSeconds"),
                            sizeBytes = o.optLong("sizeBytes"),
                            width = o.optInt("width"),
                            height = o.optInt("height"),
                            mimeType = o.optString("mimeType"),
                            fileName = o.optString("fileName"),
                            supportsStreaming = o.optBoolean("supportsStreaming", true),
                            isDocument = o.optBoolean("isDocument", false),
                            positionMs = o.optLong("positionMs"),
                            durationMs = o.optLong("durationMs"),
                            updatedAtMs = o.optLong("updatedAtMs")
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun progressFor(chatId: Long, messageId: Long): WatchProgress? =
        watchProgressList().firstOrNull { it.chatId == chatId && it.messageId == messageId }

    fun saveProgress(progress: WatchProgress) {
        val list = watchProgressList().filterNot {
            it.chatId == progress.chatId && it.messageId == progress.messageId
        }.toMutableList()
        val finished = progress.durationMs > 0 &&
            progress.positionMs > progress.durationMs - 10_000
        if (progress.positionMs >= 5_000 && !finished) list.add(0, progress)
        writeProgress(list.take(MAX_PROGRESS))
    }

    fun removeProgress(chatId: Long, messageId: Long) {
        writeProgress(watchProgressList().filterNot {
            it.chatId == chatId && it.messageId == messageId
        })
    }

    private fun writeProgress(list: List<WatchProgress>) {
        val array = JSONArray()
        for (p in list) {
            array.put(
                JSONObject()
                    .put("chatId", p.chatId).put("messageId", p.messageId)
                    .put("chatTitle", p.chatTitle).put("title", p.title)
                    .put("fileId", p.fileId).put("durationSeconds", p.durationSeconds)
                    .put("sizeBytes", p.sizeBytes).put("width", p.width).put("height", p.height)
                    .put("mimeType", p.mimeType).put("fileName", p.fileName)
                    .put("supportsStreaming", p.supportsStreaming)
                    .put("isDocument", p.isDocument)
                    .put("positionMs", p.positionMs).put("durationMs", p.durationMs)
                    .put("updatedAtMs", p.updatedAtMs)
            )
        }
        sp.edit().putString(KEY_PROGRESS, array.toString()).apply()
    }

    // ---- JSON video ----
    private fun videoList(key: String): List<VideoItem> {
        val raw = sp.getString(key, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    videoFromJson(array.optJSONObject(i) ?: continue)?.let { add(it) }
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeVideoList(key: String, list: List<VideoItem>) {
        val array = JSONArray()
        list.forEach { array.put(videoToJson(it)) }
        sp.edit().putString(key, array.toString()).apply()
    }

    private fun videoToJson(v: VideoItem): JSONObject = JSONObject()
        .put("chatId", v.chatId).put("messageId", v.messageId)
        .put("chatTitle", v.chatTitle).put("title", v.title)
        .put("caption", v.caption).put("fileName", v.fileName)
        .put("mimeType", v.mimeType).put("durationSeconds", v.durationSeconds)
        .put("width", v.width).put("height", v.height)
        .put("sizeBytes", v.sizeBytes).put("date", v.dateEpochSeconds)
        .put("fileId", v.fileId).put("thumbnailFileId", v.thumbnailFileId ?: 0)
        .put("supportsStreaming", v.supportsStreaming).put("isDocument", v.isDocument)

    private fun videoFromJson(o: JSONObject): VideoItem? {
        if (!o.has("chatId") || !o.has("messageId")) return null
        return VideoItem(
            chatId = o.optLong("chatId"),
            messageId = o.optLong("messageId"),
            chatTitle = o.optString("chatTitle"),
            title = o.optString("title"),
            caption = o.optString("caption"),
            fileName = o.optString("fileName"),
            mimeType = o.optString("mimeType"),
            durationSeconds = o.optInt("durationSeconds"),
            width = o.optInt("width"),
            height = o.optInt("height"),
            sizeBytes = o.optLong("sizeBytes"),
            dateEpochSeconds = o.optInt("date"),
            fileId = o.optInt("fileId"),
            thumbnailFileId = o.optInt("thumbnailFileId").takeIf { it != 0 },
            miniThumbnail = null,
            supportsStreaming = o.optBoolean("supportsStreaming", true),
            isDocument = o.optBoolean("isDocument", false)
        )
    }

    companion object {
        private const val KEY_API_ID = "api_id"
        private const val KEY_API_HASH = "api_hash"
        private const val ENC_PREFIX = "enc:v1:"
        private const val KEYSTORE_ALIAS = "telescreen_api_hash"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_GRID = "grid_card_dp"
        private const val KEY_DATA_SAVER = "data_saver"
        private const val KEY_AUTOPLAY = "autoplay_next"
        private const val KEY_CACHE_LIMIT = "cache_limit_mb"
        private const val KEY_SPEED = "default_speed"
        private const val KEY_HOME_FILTER = "home_source_filter"
        private const val KEY_FAVORITES = "favorite_chats"
        private const val KEY_HIDDEN = "hidden_chats"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FAV_VIDEOS = "favorite_videos"
        private const val KEY_WATCHLIST = "watchlist"
        private const val KEY_HISTORY = "history"
        private const val KEY_WATCHED = "watched_keys"
        private const val KEY_STAT_VIDEOS = "stat_videos_watched"
        private const val KEY_STAT_MS = "stat_watched_ms"
        private const val KEY_DOWNLOADS = "downloads"
        private const val KEY_PLAYER_PREFS = "player_prefs"
        private const val KEY_PROGRESS = "watch_progress"
        private const val MAX_PROGRESS = 30
        private const val MAX_LIST = 200
        private const val MAX_HISTORY = 100
    }
}
