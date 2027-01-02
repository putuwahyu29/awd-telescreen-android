package com.awd.telescreen.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.awd.telescreen.data.AudioItem
import com.awd.telescreen.data.ChatItem
import com.awd.telescreen.data.PhotoItem
import com.awd.telescreen.data.Prefs
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.td.AuthState
import com.awd.telescreen.td.TdManager
import kotlinx.coroutines.launch

/** Keadaan aplikasi yang dibagikan antarlayar. */
class AppController(val prefs: Prefs, val isTv: Boolean) {
    var language by mutableStateOf(prefs.language)
    var themeMode by mutableStateOf(prefs.themeMode)
    var gridCardDp by mutableIntStateOf(prefs.gridCardDp)
    var dataSaver by mutableStateOf(prefs.dataSaver)
    var autoplayNext by mutableStateOf(prefs.autoplayNext)
    var cacheLimitMb by mutableIntStateOf(prefs.cacheLimitMb)
    /** Naik setiap kali data lokal berubah agar daftar favorit/riwayat segar. */
    var refreshTick by mutableIntStateOf(0)
    var toast by mutableStateOf<String?>(null)
    /** PIN sudah dibuka pada sesi aplikasi ini (untuk chat tersembunyi). */
    var pinUnlocked by mutableStateOf(false)

    fun bump() { refreshTick++ }
    fun showToast(message: String) { toast = message }
}

sealed interface Screen {
    data class Tab(val tab: MainTab) : Screen
    data class ChatDetail(val chat: ChatItem) : Screen
    data class Player(val queue: List<VideoItem>, val index: Int) : Screen
    data class PhotoViewer(val photos: List<PhotoItem>, val index: Int) : Screen
    data class AudioPlayer(val audios: List<AudioItem>, val index: Int) : Screen
    data object HiddenChats : Screen
}

enum class MainTab { HOME, LIBRARY, SEARCH, DOWNLOADS, SETTINGS }

@Composable
fun AppRoot(controller: AppController) {
    val authState by TdManager.authState.collectAsState()
    val setupError by TdManager.setupError.collectAsState()
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Tab(MainTab.HOME))) }
    val screen = stack.last()
    fun navigate(next: Screen) {
        stack = if (next is Screen.Tab) listOf(next) else stack + next
    }
    fun goBack() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }
    var credentialsEditing by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(controller.toast) {
        val message = controller.toast ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        controller.toast = null
    }

    // Kembali ke Beranda setelah keluar / sesi tertutup.
    LaunchedEffect(authState) {
        if (authState is AuthState.WaitPhone || authState is AuthState.Closed) {
            stack = listOf(Screen.Tab(MainTab.HOME))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            credentialsEditing -> {
                SetupScreen(
                    controller = controller,
                    isEditing = true,
                    onDone = { credentialsEditing = false },
                    onCancel = { credentialsEditing = false }
                )
            }
            authState is AuthState.NeedCredentials -> {
                SetupScreen(
                    controller = controller,
                    isEditing = false,
                    onDone = { },
                    onCancel = null,
                    initialError = setupError
                )
            }
            authState is AuthState.Ready -> {
                MainShell(
                    controller = controller,
                    screen = screen,
                    onScreenChange = { navigate(it) },
                    onBack = { goBack() },
                    onEditCredentials = { credentialsEditing = true }
                )
            }
            else -> {
                LoginScreen(
                    controller = controller,
                    authState = authState,
                    onEditCredentials = { credentialsEditing = true }
                )
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (controller.isTv) 40.dp else 68.dp)
        ) { data ->
            Snackbar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(data.visuals.message)
            }
        }
    }

    @Suppress("UNUSED_EXPRESSION")
    scope
    @Suppress("UNUSED_EXPRESSION")
    context
}

@Composable
private fun MainShell(
    controller: AppController,
    screen: Screen,
    onScreenChange: (Screen) -> Unit,
    onBack: () -> Unit,
    onEditCredentials: () -> Unit
) {
    BackHandler(enabled = screen !is Screen.Tab) { onBack() }
    val connectionReady by TdManager.connectionReady.collectAsState()
    val currentTab = (screen as? Screen.Tab)?.tab ?: MainTab.HOME
    val showChrome = screen is Screen.Tab

    // Layout mengikuti lebar/orientasi nyata: TV rail lebar, HP landscape &
    // tablet rail ringkas, HP portrait navigasi bawah. Player/foto tetap
    // fullscreen tanpa inset; layar lain aman dari status/navigation bar.
    val fullscreen = screen is Screen.Player || screen is Screen.PhotoViewer
    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layout = layoutFor(maxWidth.value.toInt(), maxHeight.value.toInt(), controller.isTv)
        if (layout.useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showChrome) {
                    if (layout.compactRail) {
                        CompactRail(
                            controller = controller,
                            currentTab = currentTab,
                            onSelect = { onScreenChange(Screen.Tab(it)) }
                        )
                    } else {
                        TvRail(
                            controller = controller,
                            currentTab = currentTab,
                            onSelect = { onScreenChange(Screen.Tab(it)) }
                        )
                    }
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize().then(
                        if (fullscreen) Modifier
                        else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                ) {
                    ScreenContent(controller, screen, onScreenChange, onBack, onEditCredentials)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (showChrome) 56.dp else 0.dp)
                        .then(
                            if (fullscreen) Modifier
                            else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        )
                ) {
                    ScreenContent(controller, screen, onScreenChange, onBack, onEditCredentials)
                }
                if (showChrome) {
                    PhoneBottomBar(
                        controller = controller,
                        currentTab = currentTab,
                        onSelect = { onScreenChange(Screen.Tab(it)) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
    if (!connectionReady && !fullscreen) {
        Text(
            text = t(
                controller.language,
                "Tidak ada koneksi ke Telegram — menampilkan data tersimpan, video baru tidak bisa dimuat.",
                "No connection to Telegram — showing saved data, new videos cannot load."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
    }
}

@Composable
private fun ScreenContent(
    controller: AppController,
    screen: Screen,
    onScreenChange: (Screen) -> Unit,
    onBack: () -> Unit,
    onEditCredentials: () -> Unit
) {
    when (screen) {
        is Screen.Tab -> when (screen.tab) {
            MainTab.HOME -> HomeScreen(
                controller = controller,
                onOpenChat = { onScreenChange(Screen.ChatDetail(it)) },
                onPlayVideo = { queue, index -> onScreenChange(Screen.Player(queue, index)) },
                onOpenHidden = { onScreenChange(Screen.HiddenChats) }
            )
            MainTab.LIBRARY -> LibraryScreen(
                controller = controller,
                onPlayVideo = { queue, index -> onScreenChange(Screen.Player(queue, index)) },
                onOpenChat = { onScreenChange(Screen.ChatDetail(it)) }
            )
            MainTab.SEARCH -> SearchScreen(
                controller = controller,
                onOpenChat = { onScreenChange(Screen.ChatDetail(it)) },
                onPlayVideo = { queue, index -> onScreenChange(Screen.Player(queue, index)) }
            )
            MainTab.DOWNLOADS -> DownloadsScreen(
                controller = controller,
                onPlayVideo = { queue, index -> onScreenChange(Screen.Player(queue, index)) }
            )
            MainTab.SETTINGS -> SettingsScreen(
                controller = controller,
                onEditCredentials = onEditCredentials,
                onOpenHidden = { onScreenChange(Screen.HiddenChats) }
            )
        }
        is Screen.ChatDetail -> ChatScreen(
            controller = controller,
            chat = screen.chat,
            onBack = onBack,
            onPlayVideo = { queue, index -> onScreenChange(Screen.Player(queue, index)) },
            onOpenPhotos = { photos, index -> onScreenChange(Screen.PhotoViewer(photos, index)) },
            onOpenAudios = { audios, index -> onScreenChange(Screen.AudioPlayer(audios, index)) }
        )
        is Screen.Player -> PlayerScreen(
            controller = controller,
            queue = screen.queue,
            startIndex = screen.index,
            onBack = onBack
        )
        is Screen.PhotoViewer -> PhotoViewerScreen(
            controller = controller,
            photos = screen.photos,
            startIndex = screen.index,
            onBack = onBack
        )
        is Screen.AudioPlayer -> AudioPlayerScreen(
            controller = controller,
            audios = screen.audios,
            startIndex = screen.index,
            onBack = onBack
        )
        Screen.HiddenChats -> HiddenChatsScreen(
            controller = controller,
            onBack = onBack,
            onOpenChat = { onScreenChange(Screen.ChatDetail(it)) }
        )
    }
}

/** Lebar rail TV. */
val TvRailWidth = 232.dp
val RailItemWidth = 196.dp
