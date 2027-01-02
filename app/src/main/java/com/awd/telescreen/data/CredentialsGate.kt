package com.awd.telescreen.data

/**
 * Logika murni gerbang kredensial setup -> login, dipisah agar bisa
 * di-unit-test tanpa Android/TDLib.
 */
object CredentialsGate {

    /** api_hash dari tempel sering membawa spasi/baris baru: buang semua whitespace. */
    fun normalizeApiHash(raw: String): String = raw.filterNot { it.isWhitespace() }

    /** api_id hanya angka; tempel teks lain dibersihkan. */
    fun normalizeApiId(raw: String): String = raw.filter { it.isDigit() }

    fun isValid(apiId: Int, apiHash: String): Boolean =
        apiId > 0 && normalizeApiHash(apiHash).length >= 16
}

/**
 * Penjaga kirim-sekali untuk SetTdlibParameters per klien TDLib.
 *
 * TDLib memberi tahu AuthorizationStateWaitTdlibParameters lewat update,
 * dan aplikasi juga menanyakan GetAuthorizationState sesudah klien dibuat.
 * Tanpa penjaga ini parameter terkirim dua kali; kiriman kedua ditolak
 * TDLib ("unexpected authorization state") dan aplikasi sempat mengartikan
 * penolakan itu sebagai kredensial salah lalu balik ke halaman setup.
 */
class ParametersSendGate {
    private var sentForGeneration: Int = -1

    @Synchronized
    fun tryAcquire(generation: Int): Boolean {
        if (sentForGeneration == generation) return false
        sentForGeneration = generation
        return true
    }

    @Synchronized
    fun reset() {
        sentForGeneration = -1
    }
}
