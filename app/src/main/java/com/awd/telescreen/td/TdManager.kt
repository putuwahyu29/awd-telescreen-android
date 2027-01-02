package com.awd.telescreen.td

import android.content.Context
import android.os.Build
import com.awd.telescreen.BuildConfig
import com.awd.telescreen.data.AccountInfo
import com.awd.telescreen.data.AudioItem
import com.awd.telescreen.data.ChatItem
import com.awd.telescreen.data.ChatKind
import com.awd.telescreen.data.DownloadEntry
import com.awd.telescreen.data.DownloadStatus
import com.awd.telescreen.data.PhotoItem
import com.awd.telescreen.data.LoginAction
import com.awd.telescreen.data.LoginAuthKind
import com.awd.telescreen.data.LoginFlow
import com.awd.telescreen.data.LoginMethod
import com.awd.telescreen.data.ParametersSendGate
import com.awd.telescreen.data.Prefs
import com.awd.telescreen.data.ProxyInfo
import com.awd.telescreen.data.QualityOption
import com.awd.telescreen.data.SessionInfo
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.util.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface AuthState {
    data object NeedCredentials : AuthState
    data object Connecting : AuthState
    data object WaitPhone : AuthState
    data class WaitQr(val link: String) : AuthState
    data class WaitCode(val phoneNumber: String) : AuthState
    data class WaitPassword(val hint: String) : AuthState
    data object Ready : AuthState
    data object Closed : AuthState
    data class Unsupported(val description: String) : AuthState
}

class TdException(val code: Int, message: String) : Exception(message)

/**
 * Pengelola TDLib tunggal: autentikasi, chat, pencarian media, unduhan,
 * proxy, sesi, dan cache. Kode orisinal; pola streaming offset mengikuti
 * perilaku terdokumentasi TDLib (DownloadFile + UpdateFile).
 */
object TdManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var client: Client? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var prefsRef: Prefs? = null

    @Volatile
    private var currentApiId: Int = 0

    private val _authState = MutableStateFlow<AuthState>(AuthState.NeedCredentials)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    /** Pesan kegagalan setup terakhir, ditampilkan di layar setup (bukan diam). */
    private val _setupError = MutableStateFlow<String?>(null)
    val setupError: StateFlow<String?> = _setupError.asStateFlow()

    // Parameter TDLib hanya boleh dikirim sekali per klien; update
    // WaitTdlibParameters dan GetAuthorizationState bisa sama-sama memicu.
    private val parametersGate = ParametersSendGate()
    @Volatile private var clientGeneration: Int = 0

    // Permintaan login yang diantrekan selama klien dibuat ulang
    // (mis. pindah QR -> nomor HP butuh Destroy + klien baru).
    @Volatile private var pendingPhone: Pair<String, CompletableDeferred<Unit>>? = null
    @Volatile private var pendingQr: CompletableDeferred<Unit>? = null
    @Volatile private var restartingClient: Boolean = false

    private val _account = MutableStateFlow<AccountInfo?>(null)
    val account: StateFlow<AccountInfo?> = _account.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatItem>>(emptyList())
    val chats: StateFlow<List<ChatItem>> = _chats.asStateFlow()

    private val _connectionReady = MutableStateFlow(false)
    val connectionReady: StateFlow<Boolean> = _connectionReady.asStateFlow()

    private val _fileUpdates = MutableSharedFlow<TdApi.File>(
        replay = 0, extraBufferCapacity = 512
    )
    val fileUpdates: SharedFlow<TdApi.File> = _fileUpdates.asSharedFlow()

    /** Feed Beranda ala YouTube: video terbaru campuran dari chat pengguna. */
    private val _homeFeed = MutableStateFlow<List<VideoItem>>(emptyList())
    val homeFeed: StateFlow<List<VideoItem>> = _homeFeed.asStateFlow()

    private val _homeFeedLoading = MutableStateFlow(false)
    val homeFeedLoading: StateFlow<Boolean> = _homeFeedLoading.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val chatMap = ConcurrentHashMap<Long, TdApi.Chat>()
    private val fileListeners = ConcurrentHashMap<Int, MutableSet<(TdApi.File) -> Unit>>()
    private val latestFiles = ConcurrentHashMap<Int, TdApi.File>()

    @Volatile
    private var myUserId: Long = 0

    val isReady: Boolean get() = _authState.value is AuthState.Ready

    // ------------------------------------------------------------------ setup
    fun init(context: Context, prefs: Prefs) {
        appContext = context.applicationContext
        prefsRef = prefs
        _downloads.value = prefs.downloads().map {
            // Unduhan yang sedang berjalan saat aplikasi ditutup dilanjutkan statusnya.
            if (it.status == DownloadStatus.DOWNLOADING) it.copy(status = DownloadStatus.QUEUED)
            else it
        }
        if (!prefs.hasCredentials) {
            _authState.value = AuthState.NeedCredentials
            return
        }
        if (client == null) createClient(prefs)
    }

    /** Dipanggil setelah kredensial disimpan/diganti. */
    fun applyCredentials(context: Context, prefs: Prefs) {
        appContext = context.applicationContext
        prefsRef = prefs
        _setupError.value = null
        failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY"))
        val existing = client
        if (existing == null) {
            createClient(prefs)
            return
        }
        if (currentApiId == prefs.apiId) {
            // api_hash berubah saja: TDLib harus dimulai ulang agar parameter baru dipakai.
            restartClient(prefs)
        } else {
            restartClient(prefs)
        }
    }

    private fun restartClient(prefs: Prefs, destroyLocalData: Boolean = false) {
        if (restartingClient) return
        val old = client ?: run { createClient(prefs); return }
        restartingClient = true
        _authState.value = AuthState.Connecting
        // Destroy (bukan Close) untuk membatalkan login QR pra-otorisasi:
        // Close biasa mempertahankan state WaitOtherDeviceConfirmation di
        // database, jadi klien baru tetap menolak nomor HP. Destroy hanya
        // menghapus data lokal TDLib; api_id/api_hash di Prefs tetap ada.
        val function: TdApi.Function<*> =
            if (destroyLocalData) TdApi.Destroy() else TdApi.Close()
        old.send(function) { _ ->
            // Tunggu state Closed lewat handler, lalu buat klien baru.
            scope.launch {
                withTimeoutOrNull(10_000) {
                    _authState.first { it is AuthState.Closed }
                }
                client = null
                restartingClient = false
                _homeFeed.value = emptyList()
                chatMap.clear()
                _chats.value = emptyList()
                _account.value = null
                myUserId = 0
                createClient(prefs)
            }
        }
    }

    private fun createClient(prefs: Prefs) {
        val context = appContext
        if (context == null) {
            _setupError.value =
                "Aplikasi belum siap memulai koneksi Telegram. Tutup dan buka lagi aplikasinya, lalu coba lagi."
            _authState.value = AuthState.NeedCredentials
            return
        }
        if (!prefs.hasCredentials) {
            _setupError.value =
                "Kredensial belum tersimpan. Isi api_id dan api_hash lalu tekan Simpan & lanjut."
            _authState.value = AuthState.NeedCredentials
            return
        }
        _authState.value = AuthState.Connecting
        currentApiId = prefs.apiId
        clientGeneration++
        parametersGate.reset()
        // Parameter disiapkan SEBELUM klien dibuat: update
        // WaitTdlibParameters bisa datang seketika dari thread TDLib.
        pendingParameters = { buildParameters(context, prefs) }
        runCatching {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
        }
        client = runCatching {
            Client.create(
                { update -> handleUpdate(update) },
                { error -> /* handler update gagal: abaikan agar tidak crash */ },
                { error -> /* handler default gagal */ }
            )
        }.getOrElse { error ->
            _authState.value = AuthState.Unsupported(
                "TDLib gagal dimuat: ${error.message ?: error.javaClass.simpleName}"
            )
            return
        }
        // Jika update awal sudah lewat sebelum handler siap, minta state saat ini.
        // Penjaga kirim-sekali mencegah parameter terkirim dua kali.
        scope.launch {
            runCatching {
                val state = send(TdApi.GetAuthorizationState())
                if (state is TdApi.AuthorizationState) handleAuthState(state)
            }
        }
    }

    @Volatile
    private var pendingParameters: (() -> TdApi.SetTdlibParameters)? = null

    private fun buildParameters(context: Context, prefs: Prefs): TdApi.SetTdlibParameters {
        val base = File(context.filesDir, "tdlib/${prefs.apiId}")
        val dbDir = File(base, "db").apply { mkdirs() }
        val filesDir = File(base, "files").apply { mkdirs() }
        return TdApi.SetTdlibParameters(
            false,
            dbDir.absolutePath,
            filesDir.absolutePath,
            ByteArray(0),
            true,
            true,
            true,
            false,
            prefs.apiId,
            prefs.apiHash,
            if (prefs.language == "en") "en" else "id",
            Build.MODEL ?: "Android",
            Build.VERSION.RELEASE ?: "Android",
            BuildConfig.VERSION_NAME
        )
    }

    // ---------------------------------------------------------------- updates
    private fun handleUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(update.authorizationState)
            is TdApi.UpdateConnectionState ->
                _connectionReady.value = update.state is TdApi.ConnectionStateReady
            is TdApi.UpdateNewChat -> {
                chatMap[update.chat.id] = update.chat
                publishChats()
            }
            is TdApi.UpdateChatPosition -> {
                chatMap[update.chatId]?.let { chat ->
                    val positions = chat.positions?.toMutableList() ?: mutableListOf()
                    val index = positions.indexOfFirst {
                        it.list is TdApi.ChatListMain && update.position.list is TdApi.ChatListMain
                    }
                    if (update.position.order == 0L) {
                        if (index >= 0) positions.removeAt(index)
                    } else if (index >= 0) {
                        positions[index] = update.position
                    } else {
                        positions.add(update.position)
                    }
                    chat.positions = positions.toTypedArray()
                    publishChats()
                }
            }
            is TdApi.UpdateChatTitle -> chatMap[update.chatId]?.let {
                it.title = update.title; publishChats()
            }
            is TdApi.UpdateChatPhoto -> chatMap[update.chatId]?.let {
                it.photo = update.photo; publishChats()
            }
            is TdApi.UpdateChatLastMessage -> chatMap[update.chatId]?.let {
                it.lastMessage = update.lastMessage
                if (update.positions != null) it.positions = update.positions
                publishChats()
            }
            is TdApi.UpdateChatReadInbox -> chatMap[update.chatId]?.let {
                it.unreadCount = update.unreadCount; publishChats()
            }
            is TdApi.UpdateFile -> {
                latestFiles[update.file.id] = update.file
                _fileUpdates.tryEmit(update.file)
                fileListeners[update.file.id]?.toList()?.forEach { listener ->
                    runCatching { listener(update.file) }
                }
                updateDownloadFromFile(update.file)
            }
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                // Hanya kirim sekali per klien. Kiriman kedua pasti ditolak
                // TDLib dan dulu membuat aplikasi balik ke setup tanpa pesan.
                if (parametersGate.tryAcquire(clientGeneration)) {
                    val params = pendingParameters?.invoke()
                    if (params == null) {
                        parametersGate.reset()
                        _setupError.value =
                            "Kredensial tidak terbaca. Isi ulang api_id dan api_hash lalu tekan Simpan & lanjut."
                        _authState.value = AuthState.NeedCredentials
                    } else {
                        client?.send(params) { result ->
                            if (result is TdApi.Error) {
                                // Parameter ditolak Telegram: kembali ke setup
                                // DENGAN pesan alasannya, bukan diam-diam.
                                _setupError.value =
                                    "Telegram menolak kredensial: ${result.message ?: "error ${result.code}"}. " +
                                        "Periksa api_id dan api_hash dari my.telegram.org, lalu coba lagi."
                                _authState.value = AuthState.NeedCredentials
                                failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY"))
                            }
                        }
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _setupError.value = null
                _authState.value = AuthState.WaitPhone
                consumePendingLogin()
            }
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation ->
                _authState.value = AuthState.WaitQr(state.link ?: "")
            is TdApi.AuthorizationStateWaitCode ->
                _authState.value = AuthState.WaitCode(state.codeInfo?.phoneNumber ?: "")
            is TdApi.AuthorizationStateWaitPassword ->
                _authState.value = AuthState.WaitPassword(state.passwordHint ?: "")
            is TdApi.AuthorizationStateReady -> {
                _authState.value = AuthState.Ready
                scope.launch {
                    runCatching { loadAccount() }
                    runCatching { refreshChats() }
                    runCatching { refreshHomeFeed() }
                    resumeQueuedDownloads()
                    enforceCacheLimit()
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> _authState.value = AuthState.Connecting
            is TdApi.AuthorizationStateClosing -> _authState.value = AuthState.Connecting
            is TdApi.AuthorizationStateClosed -> {
                _authState.value = AuthState.Closed
                _account.value = null
            }
            is TdApi.AuthorizationStateWaitEmailAddress ->
                { _authState.value = AuthState.Unsupported("email"); failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY")) }
            is TdApi.AuthorizationStateWaitEmailCode ->
                { _authState.value = AuthState.Unsupported("email-code"); failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY")) }
            is TdApi.AuthorizationStateWaitRegistration ->
                { _authState.value = AuthState.Unsupported("registration"); failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY")) }
            is TdApi.AuthorizationStateWaitPremiumPurchase ->
                { _authState.value = AuthState.Unsupported("premium"); failPendingLogin(TdException(0, "LOGIN_STATE_NOT_READY")) }
            else -> _authState.value = AuthState.Connecting
        }
    }

    private fun authKind(): LoginAuthKind = when (_authState.value) {
        AuthState.NeedCredentials -> LoginAuthKind.NEED_CREDENTIALS
        AuthState.Connecting -> LoginAuthKind.CONNECTING
        AuthState.WaitPhone -> LoginAuthKind.WAIT_PHONE
        is AuthState.WaitQr -> LoginAuthKind.WAIT_QR
        is AuthState.WaitCode -> LoginAuthKind.WAIT_CODE
        is AuthState.WaitPassword -> LoginAuthKind.WAIT_PASSWORD
        AuthState.Ready -> LoginAuthKind.READY
        AuthState.Closed -> LoginAuthKind.CLOSED
        is AuthState.Unsupported -> LoginAuthKind.UNSUPPORTED
    }

    /** Jalankan permintaan login antrean begitu WaitPhoneNumber tiba. */
    private fun consumePendingLogin() {
        val phoneRequest = pendingPhone
        if (phoneRequest != null) {
            pendingPhone = null
            scope.launch {
                runCatching { sendPhoneNumber(phoneRequest.first) }
                    .onSuccess { phoneRequest.second.complete(Unit) }
                    .onFailure { phoneRequest.second.completeExceptionally(it) }
            }
            return
        }
        val qrRequest = pendingQr
        if (qrRequest != null) {
            pendingQr = null
            scope.launch {
                runCatching { send(TdApi.RequestQrCodeAuthentication(longArrayOf())) }
                    .onSuccess { qrRequest.complete(Unit) }
                    .onFailure { qrRequest.completeExceptionally(it) }
            }
        }
    }

    private fun failPendingLogin(error: Throwable) {
        pendingPhone?.second?.completeExceptionally(error)
        pendingPhone = null
        pendingQr?.completeExceptionally(error)
        pendingQr = null
    }

    // ------------------------------------------------------------------- send
    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): T {
        val activeClient = client ?: throw TdException(0, "TDLib belum dimulai")
        return suspendCancellableCoroutine { continuation ->
            activeClient.send(function) { result ->
                if (!continuation.isActive) return@send
                when (result) {
                    is TdApi.Error ->
                        continuation.resumeWithException(
                            TdException(result.code, result.message ?: "Error ${result.code}")
                        )
                    else -> {
                        @Suppress("UNCHECKED_CAST")
                        continuation.resume(result as T)
                    }
                }
            }
        }
    }

    private fun sendQuiet(function: TdApi.Function<*>) {
        client?.send(function) { }
    }

    // ------------------------------------------------------------------- auth
    /**
     * Pengguna memilih tab login. QR hanya diminta bila tab QR memang
     * dipilih; pindah QR -> nomor HP memulihkan state dengan Destroy
     * klien pra-login + klien baru (satu-satunya jalan menurut TDLib).
     */
    suspend fun selectLoginMethod(method: LoginMethod) {
        when (LoginFlow.onSelectMethod(method, authKind())) {
            LoginAction.REQUEST_QR -> requestQrLogin()
            LoginAction.QUEUE_QR -> queueQrLogin()
            LoginAction.RESTART_FOR_QR -> restartForQr()
            LoginAction.RESTART_FOR_PHONE -> restartForPhone()
            else -> Unit // sudah aktif / siap / tunggu state berikutnya
        }
    }

    suspend fun requestQrLogin() {
        when (LoginFlow.onSelectMethod(LoginMethod.QR, authKind())) {
            LoginAction.REQUEST_QR ->
                send(TdApi.RequestQrCodeAuthentication(longArrayOf()))
            LoginAction.QUEUE_QR -> queueQrLogin()
            LoginAction.RESTART_FOR_QR -> restartForQr()
            LoginAction.QR_ALREADY_ACTIVE -> Unit
            else -> throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
    }

    /** Muat ulang QR = sesi QR baru; link lama tidak bisa diminta ulang. */
    suspend fun refreshQrLogin() {
        when (LoginFlow.onRefreshQr(authKind())) {
            LoginAction.REQUEST_QR ->
                send(TdApi.RequestQrCodeAuthentication(longArrayOf()))
            LoginAction.QUEUE_QR -> queueQrLogin()
            LoginAction.RESTART_FOR_QR -> restartForQr()
            else -> throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
    }

    private suspend fun queueQrLogin() {
        val deferred = CompletableDeferred<Unit>()
        pendingQr = deferred
        try {
            withTimeout(60_000) { deferred.await() }
        } catch (error: CancellationException) {
            // Pengguna pindah tab: batalkan antrean agar QR tidak diminta
            // belakangan saat ia sudah memilih nomor HP.
            if (pendingQr === deferred) pendingQr = null
            throw error
        }
    }

    private suspend fun restartForQr() {
        val prefs = prefsRef ?: throw TdException(0, "LOGIN_STATE_NOT_READY")
        val deferred = CompletableDeferred<Unit>()
        pendingQr = deferred
        restartClient(prefs, destroyLocalData = true)
        withTimeout(60_000) { deferred.await() }
    }

    private suspend fun restartForPhone() {
        val prefs = prefsRef ?: throw TdException(0, "LOGIN_STATE_NOT_READY")
        restartClient(prefs, destroyLocalData = true)
        withTimeout(60_000) {
            _authState.first {
                it is AuthState.WaitPhone || it is AuthState.Ready ||
                    it is AuthState.Unsupported || it is AuthState.NeedCredentials
            }
        }
        if (_authState.value !is AuthState.WaitPhone) {
            throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
    }

    suspend fun submitPhone(phone: String) {
        val trimmed = phone.trim()
        when (LoginFlow.onSubmitPhone(authKind())) {
            LoginAction.SUBMIT_PHONE -> sendPhoneNumber(trimmed)
            LoginAction.QUEUE_PHONE -> {
                val deferred = CompletableDeferred<Unit>()
                pendingPhone = trimmed to deferred
                try {
                    withTimeout(60_000) { deferred.await() }
                } catch (error: CancellationException) {
                    if (pendingPhone?.second === deferred) pendingPhone = null
                    throw error
                }
            }
            LoginAction.RESTART_FOR_PHONE -> {
                // QR terlanjur diminta: antrekan nomornya, pulihkan state
                // dengan klien baru, nomor terkirim begitu siap.
                val prefs = prefsRef ?: throw TdException(0, "LOGIN_STATE_NOT_READY")
                val deferred = CompletableDeferred<Unit>()
                pendingPhone = trimmed to deferred
                restartClient(prefs, destroyLocalData = true)
                withTimeout(60_000) { deferred.await() }
            }
            else -> throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
    }

    private suspend fun sendPhoneNumber(phone: String) {
        send(
            TdApi.SetAuthenticationPhoneNumber(
                phone,
                TdApi.PhoneNumberAuthenticationSettings(
                    false, false, false, false, false, null, emptyArray()
                )
            )
        )
    }

    suspend fun submitCode(code: String) {
        if (!LoginFlow.canSubmitCode(authKind())) {
            throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
        send(TdApi.CheckAuthenticationCode(code.trim()))
    }

    suspend fun submitPassword(password: String) {
        if (!LoginFlow.canSubmitPassword(authKind())) {
            throw TdException(0, "LOGIN_STATE_NOT_READY")
        }
        send(TdApi.CheckAuthenticationPassword(password))
    }

    suspend fun logOut() {
        runCatching { send(TdApi.LogOut()) }
        chatMap.clear()
        _chats.value = emptyList()
        _account.value = null
        myUserId = 0
    }

    private suspend fun loadAccount() {
        val me = send(TdApi.GetMe())
        myUserId = me.id
        _account.value = AccountInfo(
            userId = me.id,
            firstName = me.firstName ?: "",
            lastName = me.lastName ?: "",
            username = me.usernames?.activeUsernames?.firstOrNull() ?: "",
            phoneNumber = me.phoneNumber ?: ""
        )
        publishChats()
    }

    // ------------------------------------------------------------------ chats
    suspend fun refreshChats() {
        if (!isReady) return
        // LoadChats memuat bertahap; error 404 berarti semua chat sudah dimuat.
        repeat(12) {
            val result = runCatching { send(TdApi.LoadChats(TdApi.ChatListMain(), 100)) }
            if (result.isFailure) return@repeat
        }
        runCatching { send(TdApi.GetChats(TdApi.ChatListMain(), 1000)) }
        publishChats()
    }

    /**
     * Muat feed Beranda: ambil video terbaru dari chat favorit, disematkan,
     * lalu chat paling baru (maks 12 chat, 8 video per chat), gabung dan
     * urutkan terbaru dulu. Chat tersembunyi tidak ikut. Ini data nyata
     * TDLib, bukan rekomendasi server seperti YouTube.
     */
    suspend fun refreshHomeFeed() {
        if (!isReady || _homeFeedLoading.value) return
        val candidates = _chats.value
            .filter { !it.isHidden }
            .sortedWith(
                compareByDescending<ChatItem> { it.isFavorite }
                    .thenByDescending { it.isPinned }
                    .thenByDescending { it.order }
            )
            .take(12)
        if (candidates.isEmpty()) return
        _homeFeedLoading.value = true
        try {
            val merged = coroutineScope {
                candidates.map { chat ->
                    async(Dispatchers.IO) {
                        runCatching {
                            searchChatVideos(chat.id, "", 0, limit = 8).videos
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten()
            }
            _homeFeed.value = merged
                .distinctBy { it.key }
                .sortedByDescending { it.dateEpochSeconds }
                .take(60)
        } finally {
            _homeFeedLoading.value = false
        }
    }

    fun publishChats() {
        val prefs = prefsRef
        val favorites = prefs?.favoriteChatIds() ?: emptySet()
        val hidden = prefs?.hiddenChatIds() ?: emptySet()
        val items = chatMap.values.mapNotNull { chat ->
            val position = chat.positions?.firstOrNull { it.list is TdApi.ChatListMain }
                ?: return@mapNotNull null
            if (position.order == 0L) return@mapNotNull null
            val kind = when (val type = chat.type) {
                is TdApi.ChatTypePrivate ->
                    if (type.userId == myUserId && myUserId != 0L) ChatKind.SAVED
                    else ChatKind.PRIVATE
                is TdApi.ChatTypeSupergroup ->
                    if (type.isChannel) ChatKind.CHANNEL else ChatKind.GROUP
                is TdApi.ChatTypeBasicGroup -> ChatKind.GROUP
                else -> ChatKind.OTHER
            }
            ChatItem(
                id = chat.id,
                title = chat.title ?: "",
                kind = kind,
                order = position.order,
                isPinned = position.isPinned,
                unreadCount = chat.unreadCount,
                lastMessageDate = chat.lastMessage?.date ?: 0,
                photoFileId = chat.photo?.small?.id,
                miniThumbnail = chat.photo?.minithumbnail?.data,
                isFavorite = favorites.contains(chat.id),
                isHidden = hidden.contains(chat.id)
            )
        }.sortedWith(
            compareByDescending<ChatItem> { it.kind == ChatKind.SAVED }
                .thenByDescending { it.isPinned }
                .thenByDescending { it.order }
        )
        _chats.value = items
    }

    fun chatTitle(chatId: Long): String = chatMap[chatId]?.title ?: ""

    suspend fun savedMessagesChatId(): Long? {
        _chats.value.firstOrNull { it.kind == ChatKind.SAVED }?.let { return it.id }
        if (myUserId == 0L) runCatching { loadAccount() }
        if (myUserId == 0L) return null
        val chat = runCatching { send(TdApi.CreatePrivateChat(myUserId, false)) }.getOrNull()
            ?: return null
        chatMap[chat.id] = chat
        publishChats()
        return chat.id
    }

    // ------------------------------------------------------------- media cari
    data class VideoPage(val videos: List<VideoItem>, val nextFromMessageId: Long, val total: Int)
    data class PhotoPage(val photos: List<PhotoItem>, val nextFromMessageId: Long, val total: Int)
    data class AudioPage(val audios: List<AudioItem>, val nextFromMessageId: Long, val total: Int)

    suspend fun searchChatVideos(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int = 40
    ): VideoPage {
        val found = send(
            TdApi.SearchChatMessages(
                chatId, null, query, null, fromMessageId, 0, limit,
                TdApi.SearchMessagesFilterVideo()
            )
        )
        val videos = found.messages.orEmpty().mapNotNull { messageToVideo(it) }
        return VideoPage(videos, found.nextFromMessageId, found.totalCount)
    }

    suspend fun searchChatDocumentVideos(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int = 40
    ): VideoPage {
        val found = send(
            TdApi.SearchChatMessages(
                chatId, null, query, null, fromMessageId, 0, limit,
                TdApi.SearchMessagesFilterDocument()
            )
        )
        val videos = found.messages.orEmpty().mapNotNull { messageToVideo(it) }
        return VideoPage(videos, found.nextFromMessageId, found.totalCount)
    }

    suspend fun searchChatPhotos(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int = 40
    ): PhotoPage {
        val found = send(
            TdApi.SearchChatMessages(
                chatId, null, query, null, fromMessageId, 0, limit,
                TdApi.SearchMessagesFilterPhoto()
            )
        )
        val photos = found.messages.orEmpty().mapNotNull { messageToPhoto(it) }
        return PhotoPage(photos, found.nextFromMessageId, found.totalCount)
    }

    suspend fun searchChatAudios(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int = 40
    ): AudioPage {
        val found = send(
            TdApi.SearchChatMessages(
                chatId, null, query, null, fromMessageId, 0, limit,
                TdApi.SearchMessagesFilterAudio()
            )
        )
        val audios = found.messages.orEmpty().mapNotNull { messageToAudio(it) }
        return AudioPage(audios, found.nextFromMessageId, found.totalCount)
    }

    data class GlobalVideoPage(
        val videos: List<VideoItem>,
        val nextOffset: String,
        val total: Int
    )

    suspend fun searchGlobalVideos(query: String, offset: String, limit: Int = 40): GlobalVideoPage {
        val found = send(
            TdApi.SearchMessages(
                TdApi.ChatListMain(), query, offset, limit,
                TdApi.SearchMessagesFilterVideo(), null, 0, 0
            )
        )
        val videos = found.messages.orEmpty().mapNotNull { messageToVideo(it) }
        return GlobalVideoPage(videos, found.nextOffset ?: "", found.totalCount)
    }

    private fun messageToVideo(message: TdApi.Message): VideoItem? {
        val chatTitle = chatTitle(message.chatId)
        return when (val content = message.content) {
            is TdApi.MessageVideo -> {
                val video = content.video ?: return null
                val file = video.video ?: return null
                val caption = content.caption?.text ?: ""
                VideoItem(
                    chatId = message.chatId,
                    messageId = message.id,
                    chatTitle = chatTitle,
                    title = Format.videoTitle(caption, video.fileName, "Video"),
                    caption = caption,
                    fileName = video.fileName ?: "",
                    mimeType = video.mimeType ?: "",
                    durationSeconds = video.duration,
                    width = video.width,
                    height = video.height,
                    sizeBytes = fileSize(file),
                    dateEpochSeconds = message.date,
                    fileId = file.id,
                    thumbnailFileId = video.thumbnail?.file?.id,
                    miniThumbnail = video.minithumbnail?.data,
                    supportsStreaming = video.supportsStreaming,
                    isDocument = false,
                    alternatives = content.alternativeVideos.orEmpty().mapNotNull { alt ->
                        val altFile = alt.video ?: return@mapNotNull null
                        QualityOption(altFile.id, alt.width, alt.height, fileSize(altFile))
                    }
                )
            }
            is TdApi.MessageDocument -> {
                val document = content.document ?: return null
                val mime = document.mimeType ?: ""
                val name = document.fileName ?: ""
                if (!isVideoDocument(mime, name)) return null
                val file = document.document ?: return null
                val caption = content.caption?.text ?: ""
                VideoItem(
                    chatId = message.chatId,
                    messageId = message.id,
                    chatTitle = chatTitle,
                    title = Format.videoTitle(caption, name, "Video"),
                    caption = caption,
                    fileName = name,
                    mimeType = mime,
                    durationSeconds = 0,
                    width = 0,
                    height = 0,
                    sizeBytes = fileSize(file),
                    dateEpochSeconds = message.date,
                    fileId = file.id,
                    thumbnailFileId = document.thumbnail?.file?.id,
                    miniThumbnail = document.minithumbnail?.data,
                    supportsStreaming = false,
                    isDocument = true
                )
            }
            else -> null
        }
    }

    private fun messageToPhoto(message: TdApi.Message): PhotoItem? {
        val content = message.content as? TdApi.MessagePhoto ?: return null
        val photo = content.photo ?: return null
        val sizes = photo.sizes.orEmpty().filter { it.photo != null }
        if (sizes.isEmpty()) return null
        val largest = sizes.maxByOrNull { it.width * it.height } ?: return null
        val thumb = sizes.minByOrNull { it.width * it.height }
        return PhotoItem(
            chatId = message.chatId,
            messageId = message.id,
            chatTitle = chatTitle(message.chatId),
            caption = content.caption?.text ?: "",
            dateEpochSeconds = message.date,
            fileId = largest.photo.id,
            thumbnailFileId = thumb?.photo?.id,
            miniThumbnail = photo.minithumbnail?.data,
            width = largest.width,
            height = largest.height,
            sizeBytes = fileSize(largest.photo)
        )
    }

    private fun messageToAudio(message: TdApi.Message): AudioItem? {
        val content = message.content as? TdApi.MessageAudio ?: return null
        val audio = content.audio ?: return null
        val file = audio.audio ?: return null
        val title = audio.title?.takeIf { it.isNotBlank() }
            ?: Format.videoTitle(content.caption?.text, audio.fileName, "Audio")
        return AudioItem(
            chatId = message.chatId,
            messageId = message.id,
            chatTitle = chatTitle(message.chatId),
            title = title,
            performer = audio.performer ?: "",
            durationSeconds = audio.duration,
            dateEpochSeconds = message.date,
            fileId = file.id,
            sizeBytes = fileSize(file),
            mimeType = audio.mimeType ?: "",
            thumbnailFileId = audio.albumCoverThumbnail?.file?.id,
            miniThumbnail = audio.albumCoverMinithumbnail?.data
        )
    }

    private fun fileSize(file: TdApi.File?): Long {
        if (file == null) return 0
        return if (file.size > 0) file.size else file.expectedSize
    }

    private fun isVideoDocument(mime: String, fileName: String): Boolean {
        if (mime.startsWith("video/")) return true
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "mpg", "mpeg", "3gp")
    }

    // ------------------------------------------------------------------ files
    fun latestFile(fileId: Int): TdApi.File? = latestFiles[fileId]

    suspend fun getFile(fileId: Int): TdApi.File? =
        runCatching { send(TdApi.GetFile(fileId)) }.getOrNull()?.also {
            latestFiles[fileId] = it
        }

    /** Minta TDLib mengunduh mulai [offset] (memindahkan jendela kontigu). */
    fun requestDownload(fileId: Int, offset: Long, priority: Int = 32, limit: Long = 0) {
        sendQuiet(TdApi.DownloadFile(fileId, priority, offset, limit, false))
    }

    fun cancelDownload(fileId: Int) {
        sendQuiet(TdApi.CancelDownloadFile(fileId, false))
    }

    fun registerFileListener(fileId: Int, listener: (TdApi.File) -> Unit): () -> Unit {
        val set = fileListeners.getOrPut(fileId) {
            ConcurrentHashMap.newKeySet()
        }
        set.add(listener)
        latestFiles[fileId]?.let { runCatching { listener(it) } }
        return { set.remove(listener) }
    }

    /**
     * Unduh file kecil (thumbnail/foto) sampai selesai dan kembalikan path lokal.
     * Mengembalikan null bila gagal/timeout.
     */
    suspend fun downloadFileFully(fileId: Int, priority: Int = 8, timeoutMs: Long = 30_000): String? {
        val current = getFile(fileId)
        val local = current?.local
        if (local != null && local.isDownloadingCompleted && !local.path.isNullOrEmpty()) {
            return local.path
        }
        requestDownload(fileId, 0, priority)
        val done = withTimeoutOrNull(timeoutMs) {
            fileUpdates.first { file ->
                file.id == fileId && file.local != null &&
                    file.local.isDownloadingCompleted && !file.local.path.isNullOrEmpty()
            }
        }
        return done?.local?.path ?: getFile(fileId)?.local?.path?.takeIf { it.isNotEmpty() }
    }

    // --------------------------------------------------------------- unduhan
    fun startDownload(video: VideoItem) {
        val current = _downloads.value
        if (current.any { it.key == video.key && it.status != DownloadStatus.CANCELLED }) return
        val entry = DownloadEntry(video, DownloadStatus.DOWNLOADING)
        _downloads.value = listOf(entry) + current.filterNot { it.key == video.key }
        persistDownloads()
        requestDownload(video.fileId, 0, priority = 16)
        scope.launch {
            // File mungkin sudah selesai di cache.
            getFile(video.fileId)?.let { updateDownloadFromFile(it) }
        }
    }

    fun cancelDownloadEntry(entry: DownloadEntry) {
        cancelDownload(entry.video.fileId)
        updateDownload(entry.key) { it.copy(status = DownloadStatus.CANCELLED) }
    }

    fun removeDownloadEntry(entry: DownloadEntry, deleteFile: Boolean) {
        if (entry.status == DownloadStatus.DOWNLOADING) cancelDownload(entry.video.fileId)
        if (deleteFile) sendQuiet(TdApi.DeleteFile(entry.video.fileId))
        _downloads.value = _downloads.value.filterNot { it.key == entry.key }
        persistDownloads()
    }

    private fun resumeQueuedDownloads() {
        _downloads.value.filter { it.status == DownloadStatus.QUEUED }.forEach { entry ->
            updateDownload(entry.key) { it.copy(status = DownloadStatus.DOWNLOADING) }
            requestDownload(entry.video.fileId, 0, priority = 16)
        }
    }

    private fun updateDownloadFromFile(file: TdApi.File) {
        val local = file.local ?: return
        val match = _downloads.value.firstOrNull { it.video.fileId == file.id } ?: return
        if (match.status == DownloadStatus.CANCELLED) return
        val newStatus = when {
            local.isDownloadingCompleted -> DownloadStatus.DONE
            local.isDownloadingActive -> DownloadStatus.DOWNLOADING
            else -> match.status
        }
        if (newStatus != match.status ||
            local.downloadedSize != match.downloadedBytes ||
            (local.path ?: "") != match.localPath
        ) {
            updateDownload(match.key) {
                it.copy(
                    status = newStatus,
                    downloadedBytes = local.downloadedSize,
                    localPath = local.path ?: ""
                )
            }
        }
    }

    private fun updateDownload(key: String, transform: (DownloadEntry) -> DownloadEntry) {
        _downloads.value = _downloads.value.map { if (it.key == key) transform(it) else it }
        persistDownloads()
    }

    private fun persistDownloads() {
        prefsRef?.saveDownloads(_downloads.value)
    }

    // ------------------------------------------------------- aksi pesan/video
    suspend fun forwardToSaved(video: VideoItem): Boolean {
        val savedId = savedMessagesChatId() ?: return false
        if (savedId == video.chatId) return true
        return runCatching {
            send(
                TdApi.ForwardMessages(
                    savedId, null, video.chatId, longArrayOf(video.messageId), null, false, false
                )
            )
        }.isSuccess
    }

    suspend fun messageLink(video: VideoItem): String? =
        runCatching {
            send(TdApi.GetMessageLink(video.chatId, video.messageId, 0, 0, "", false, false)).link
        }.getOrNull()?.takeIf { it.isNotBlank() }

    // ------------------------------------------------------------------ proxy
    suspend fun listProxies(): List<ProxyInfo> {
        val result = runCatching { send(TdApi.GetProxies()) }.getOrNull() ?: return emptyList()
        return result.proxies.orEmpty().map { added ->
            ProxyInfo(
                id = added.id,
                server = added.proxy?.server ?: "",
                port = added.proxy?.port ?: 0,
                typeLabel = when (added.proxy?.type) {
                    is TdApi.ProxyTypeMtproto -> "MTProto"
                    is TdApi.ProxyTypeSocks5 -> "SOCKS5"
                    is TdApi.ProxyTypeHttp -> "HTTP"
                    else -> "Proxy"
                },
                isEnabled = added.isEnabled
            )
        }
    }

    suspend fun addMtprotoProxy(server: String, port: Int, secret: String): Boolean =
        runCatching {
            send(
                TdApi.AddProxy(
                    TdApi.Proxy(server.trim(), port, TdApi.ProxyTypeMtproto(secret.trim())),
                    true, "TeleScreen"
                )
            )
        }.isSuccess

    suspend fun addSocks5Proxy(
        server: String, port: Int, username: String, password: String
    ): Boolean = runCatching {
        send(
            TdApi.AddProxy(
                TdApi.Proxy(
                    server.trim(), port,
                    TdApi.ProxyTypeSocks5(username.trim(), password)
                ),
                true, "TeleScreen"
            )
        )
    }.isSuccess

    suspend fun enableProxy(proxyId: Int): Boolean =
        runCatching { send(TdApi.EnableProxy(proxyId)) }.isSuccess

    suspend fun disableProxy(): Boolean =
        runCatching { send(TdApi.DisableProxy()) }.isSuccess

    suspend fun removeProxy(proxyId: Int): Boolean =
        runCatching { send(TdApi.RemoveProxy(proxyId)) }.isSuccess

    // ------------------------------------------------------------------- sesi
    suspend fun activeSessions(): List<SessionInfo> {
        val result = runCatching { send(TdApi.GetActiveSessions()) }.getOrNull()
            ?: return emptyList()
        return result.sessions.orEmpty().map { session ->
            SessionInfo(
                id = session.id,
                isCurrent = session.isCurrent,
                appName = session.applicationName ?: "",
                deviceModel = session.deviceModel ?: "",
                platform = session.platform ?: "",
                location = session.location ?: "",
                lastActiveDate = session.lastActiveDate
            )
        }.sortedByDescending { it.isCurrent }
    }

    // ------------------------------------------------------------------ cache
    suspend fun storageSizeBytes(): Long =
        runCatching { send(TdApi.GetStorageStatistics(0)).size }.getOrDefault(0)

    /** Bersihkan cache sampai tersisa [keepBytes] (0 = hapus semua yang bisa). */
    suspend fun optimizeStorage(keepBytes: Long): Long {
        val result = runCatching {
            send(
                TdApi.OptimizeStorage(
                    keepBytes, 0, 0, 0, emptyArray(), longArrayOf(), longArrayOf(), false, 0
                )
            )
        }.getOrNull()
        return result?.size ?: storageSizeBytes()
    }

    fun enforceCacheLimit() {
        val prefs = prefsRef ?: return
        val limitMb = prefs.cacheLimitMb
        if (limitMb <= 0 || !isReady) return
        scope.launch {
            val size = storageSizeBytes()
            val limit = limitMb.toLong() * 1024 * 1024
            if (size > limit) optimizeStorage(limit)
        }
    }
}
