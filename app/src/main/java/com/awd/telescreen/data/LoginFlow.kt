package com.awd.telescreen.data

/**
 * Logika murni state machine login QR <-> nomor HP, dipisah agar bisa
 * di-unit-test tanpa Android/TDLib.
 *
 * Aturan TDLib yang menentukan semuanya:
 * - `requestQrCodeAuthentication` hanya sah saat WaitPhoneNumber, dan
 *   sesudahnya state pindah ke WaitOtherDeviceConfirmation.
 * - `setAuthenticationPhoneNumber` hanya sah saat WaitPhoneNumber
 *   (atau WaitCode/WaitPassword untuk ganti nomor). Di state QR ia
 *   ditolak: "Call to setAuthenticationPhoneNumber unexpected".
 * - Tidak ada fungsi membatalkan QR. Satu-satunya jalan kembali ke
 *   login nomor HP sesudah QR diminta adalah Destroy klien pra-login
 *   (menghapus data lokal TDLib, kredensial api_id/api_hash di Prefs
 *   tidak ikut hilang) lalu membuat klien baru sampai WaitPhoneNumber.
 */
enum class LoginMethod { QR, PHONE }

enum class LoginAuthKind {
    NEED_CREDENTIALS, CONNECTING, WAIT_PHONE, WAIT_QR,
    WAIT_CODE, WAIT_PASSWORD, READY, CLOSED, UNSUPPORTED
}

enum class LoginAction {
    /** Minta QR sekarang (state WaitPhoneNumber). */
    REQUEST_QR,

    /** QR sudah aktif, tidak perlu apa-apa. */
    QR_ALREADY_ACTIVE,

    /** Antrekan permintaan QR sampai WaitPhoneNumber tiba. */
    QUEUE_QR,

    /** Destroy klien pra-login, buat ulang, lalu minta QR. */
    RESTART_FOR_QR,

    /** Siap mengisi/mengirim nomor HP. */
    PHONE_READY,

    /** Destroy klien pra-login, buat ulang, tunggu WaitPhoneNumber. */
    RESTART_FOR_PHONE,

    /** Antrekan nomor HP sampai WaitPhoneNumber tiba. */
    QUEUE_PHONE,

    /** Kirim nomor HP sekarang. */
    SUBMIT_PHONE,

    /** Tunggu state berikutnya, jangan kirim apa pun. */
    WAIT,

    /** Aksi tidak sah di state ini. */
    NOT_ALLOWED
}

object LoginFlow {

    /** Di TV QR paling mudah; di HP nomor HP yang masuk akal sebagai awal. */
    fun defaultMethod(isTv: Boolean): LoginMethod =
        if (isTv) LoginMethod.QR else LoginMethod.PHONE

    /** Pengguna memilih tab [method] saat state [kind]. */
    fun onSelectMethod(method: LoginMethod, kind: LoginAuthKind): LoginAction =
        when (method) {
            LoginMethod.QR -> when (kind) {
                LoginAuthKind.WAIT_PHONE -> LoginAction.REQUEST_QR
                LoginAuthKind.WAIT_QR -> LoginAction.QR_ALREADY_ACTIVE
                LoginAuthKind.CONNECTING, LoginAuthKind.CLOSED -> LoginAction.QUEUE_QR
                LoginAuthKind.WAIT_CODE, LoginAuthKind.WAIT_PASSWORD ->
                    LoginAction.RESTART_FOR_QR
                else -> LoginAction.NOT_ALLOWED
            }
            LoginMethod.PHONE -> when (kind) {
                LoginAuthKind.WAIT_PHONE -> LoginAction.PHONE_READY
                LoginAuthKind.WAIT_QR -> LoginAction.RESTART_FOR_PHONE
                LoginAuthKind.CONNECTING, LoginAuthKind.CLOSED -> LoginAction.WAIT
                else -> LoginAction.NOT_ALLOWED
            }
        }

    /** Pengguna menekan Kirim kode saat state [kind]. */
    fun onSubmitPhone(kind: LoginAuthKind): LoginAction = when (kind) {
        // WaitCode/WaitPassword: setAuthenticationPhoneNumber sah untuk
        // ganti nomor / kirim ulang selama tidak ada query pending.
        LoginAuthKind.WAIT_PHONE,
        LoginAuthKind.WAIT_CODE,
        LoginAuthKind.WAIT_PASSWORD -> LoginAction.SUBMIT_PHONE
        LoginAuthKind.WAIT_QR -> LoginAction.RESTART_FOR_PHONE
        LoginAuthKind.CONNECTING, LoginAuthKind.CLOSED -> LoginAction.QUEUE_PHONE
        else -> LoginAction.NOT_ALLOWED
    }

    /** Pengguna menekan Muat ulang QR saat state [kind]. */
    fun onRefreshQr(kind: LoginAuthKind): LoginAction = when (kind) {
        LoginAuthKind.WAIT_PHONE -> LoginAction.REQUEST_QR
        // Link QR sebenarnya diperbarui TDLib otomatis; muat ulang manual
        // berarti sesi QR baru lewat klien baru.
        LoginAuthKind.WAIT_QR -> LoginAction.RESTART_FOR_QR
        LoginAuthKind.CONNECTING, LoginAuthKind.CLOSED -> LoginAction.QUEUE_QR
        else -> LoginAction.NOT_ALLOWED
    }

    fun canSubmitCode(kind: LoginAuthKind): Boolean = kind == LoginAuthKind.WAIT_CODE

    fun canSubmitPassword(kind: LoginAuthKind): Boolean =
        kind == LoginAuthKind.WAIT_PASSWORD
}
