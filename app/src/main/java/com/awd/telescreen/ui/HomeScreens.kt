package com.awd.telescreen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.awd.telescreen.data.ChatItem
import com.awd.telescreen.data.ChatKind
import com.awd.telescreen.data.DownloadStatus
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.launch

fun chatKindLabel(controller: AppController, kind: ChatKind): String {
    val strings = stringsFor(controller.language)
    return when (kind) {
        ChatKind.SAVED -> strings.savedMessages
        ChatKind.CHANNEL -> strings.channels
        ChatKind.GROUP -> strings.groups
        ChatKind.PRIVATE -> strings.privateChats
        ChatKind.OTHER -> t(controller.language, "Chat", "Chat")
    }
}

fun chatKindIcon(kind: ChatKind): IconKind = when (kind) {
    ChatKind.SAVED -> IconKind.SAVED
    ChatKind.CHANNEL -> IconKind.CHANNEL
    ChatKind.GROUP -> IconKind.GROUP
    ChatKind.PRIVATE -> IconKind.USER
    ChatKind.OTHER -> IconKind.VIDEO
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            AppIcon(IconKind.SEARCH, MaterialTheme.colorScheme.onSurfaceVariant, size = if (LocalIsTv.current) 22.dp else 20.dp)
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconActionButton(
                    icon = IconKind.CLOSE,
                    contentDescription = "Clear",
                    onClick = { onValueChange("") },
                    size = 44.dp, iconSize = 18.dp,
                    container = Color.Transparent
                )
            }
        } else null,
        singleLine = true,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

/**
 * Filter sumber beranda. Video TIDAK ditampilkan sebagai campuran semua
 * chat: pengguna memilih dulu jenis sumber (Channel/Grup/Chat/Favorit),
 * lalu satu channel/grup/chat, baru video dari sumber itu yang tampil
 * (layar chat). Pilihan filter terakhir diingat.
 */
private enum class ChatFilter(val prefKey: String) {
    CHANNELS("channels"), GROUPS("groups"), PRIVATE("private"), FAVORITES("favorites");

    companion object {
        fun fromPref(key: String): ChatFilter =
            entries.firstOrNull { it.prefKey == key } ?: CHANNELS
    }
}

@Composable
fun HomeScreen(
    controller: AppController,
    onOpenChat: (ChatItem) -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit,
    onOpenHidden: () -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val chats by TdManager.chats.collectAsState()
    val account by TdManager.account.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember {
        mutableStateOf(ChatFilter.fromPref(controller.prefs.homeSourceFilter))
    }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick
    val continueWatching = controller.prefs.watchProgressList()
        .filterNot { controller.prefs.hiddenChatIds().contains(it.chatId) }
    val hiddenCount = chats.count { it.isHidden }
    val isTv = controller.isTv
    val hPad = if (isTv) 48.dp else 16.dp

    fun selectFilter(next: ChatFilter) {
        filter = next
        controller.prefs.homeSourceFilter = next.prefKey
    }

    val visibleChats = chats.filter { chat ->
        if (chat.isHidden) return@filter false
        val matchesQuery = query.isBlank() ||
            chat.title.contains(query.trim(), ignoreCase = true)
        val matchesFilter = when (filter) {
            ChatFilter.CHANNELS -> chat.kind == ChatKind.CHANNEL
            ChatFilter.GROUPS -> chat.kind == ChatKind.GROUP
            ChatFilter.PRIVATE -> chat.kind == ChatKind.PRIVATE || chat.kind == ChatKind.SAVED
            ChatFilter.FAVORITES -> chat.isFavorite
        }
        matchesQuery && matchesFilter
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = hPad,
            vertical = if (isTv) 28.dp else 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp)
    ) {
        // Top bar ringkas ala YouTube: logo + nama, muat ulang, avatar akun.
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(if (isTv) 12.dp else 8.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(if (isTv) 8.dp else 6.dp)
                ) {
                    AppIcon(
                        IconKind.PLAY, MaterialTheme.colorScheme.onPrimary,
                        size = if (isTv) 24.dp else 18.dp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    strings.appName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconActionButton(
                    icon = IconKind.REFRESH,
                    contentDescription = t(language, "Muat ulang", "Reload"),
                    onClick = {
                        if (!refreshing) {
                            refreshing = true
                            scope.launch {
                                runCatching { TdManager.refreshChats() }
                                refreshing = false
                            }
                        }
                    },
                    size = if (isTv) 52.dp else 40.dp,
                    iconSize = if (isTv) 24.dp else 20.dp,
                    container = Color.Transparent
                )
                account?.let { acc ->
                    Spacer(Modifier.width(4.dp))
                    AvatarImage(null, null, acc.displayName, size = if (isTv) 44.dp else 32.dp)
                }
            }
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = strings.searchChatsHint,
                modifier = Modifier.fillMaxWidth()
            )
        }
        // Chip filter sumber: Channel | Grup | Chat | Favorit.
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(strings.channels, filter == ChatFilter.CHANNELS,
                        { selectFilter(ChatFilter.CHANNELS) }, icon = IconKind.CHANNEL)
                }
                item {
                    FilterChip(strings.groups, filter == ChatFilter.GROUPS,
                        { selectFilter(ChatFilter.GROUPS) }, icon = IconKind.GROUP)
                }
                item {
                    FilterChip(strings.privateChats, filter == ChatFilter.PRIVATE,
                        { selectFilter(ChatFilter.PRIVATE) }, icon = IconKind.USER)
                }
                item {
                    FilterChip(strings.favorites, filter == ChatFilter.FAVORITES,
                        { selectFilter(ChatFilter.FAVORITES) }, icon = IconKind.STAR)
                }
                if (hiddenCount > 0) {
                    item {
                        FilterChip(
                            t(language, "Tersembunyi", "Hidden"),
                            false, onOpenHidden, icon = IconKind.EYE_OFF
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = t(
                    language,
                    "Pilih channel, grup, atau chat untuk melihat videonya.",
                    "Pick a channel, group, or chat to see its videos."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (chats.isEmpty()) {
            item { LoadingState(strings.loadingChats) }
        } else if (visibleChats.isEmpty()) {
            item {
                EmptyState(
                    title = if (query.isNotBlank()) strings.searchNoResults else strings.noChats,
                    hint = t(
                        language,
                        "Tidak ada sumber di filter ini. Coba filter lain.",
                        "No sources in this filter. Try another filter."
                    ),
                    icon = IconKind.SEARCH
                )
            }
        } else {
            items(visibleChats, key = { it.id }) { chat ->
                ChatRow(
                    controller = controller,
                    chat = chat,
                    onClick = { onOpenChat(chat) }
                )
            }
        }
        // Lanjutkan menonton milik pengguna sendiri, di bawah pemilih sumber.
        if (continueWatching.isNotEmpty() && query.isBlank()) {
            item {
                Column {
                    Spacer(Modifier.height(6.dp))
                    SectionTitle(strings.continueWatching, icon = IconKind.HISTORY)
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueWatching, key = { it.key }) { progress ->
                            val video = progress.toVideoItem()
                            Box(modifier = Modifier.width(if (isTv) 320.dp else 240.dp)) {
                                VideoCard(
                                    controller = controller,
                                    video = video,
                                    showChatTitle = true,
                                    onClick = {
                                        val queue = continueWatching.map { it.toVideoItem() }
                                        onPlayVideo(queue, queue.indexOf(video).coerceAtLeast(0))
                                    }
                                )
                                IconActionButton(
                                    icon = IconKind.CLOSE,
                                    contentDescription = strings.removeFromContinue,
                                    onClick = {
                                        controller.prefs.removeProgress(
                                            progress.chatId, progress.messageId
                                        )
                                        controller.bump()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp),
                                    size = 36.dp, iconSize = 16.dp,
                                    tint = Color.White,
                                    container = Color.Black.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatRow(
    controller: AppController,
    chat: ChatItem,
    onClick: () -> Unit,
    showUnhide: Boolean = false
) {
    val language = controller.language
    var showOptions by remember { mutableStateOf(false) }
    val displayTitle = if (chat.kind == ChatKind.SAVED)
        stringsFor(language).savedMessages else chat.title.ifBlank { "Telegram" }

    FocusableCard(
        onClick = onClick,
        onLongClick = { showOptions = true },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (controller.isTv) 16.dp else 12.dp, vertical = if (controller.isTv) 13.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarImage(
                fileId = chat.photoFileId,
                miniThumbnail = chat.miniThumbnail,
                title = displayTitle,
                size = if (controller.isTv) 56.dp else 44.dp
            )
            Spacer(Modifier.width(if (controller.isTv) 16.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.isFavorite) {
                        Spacer(Modifier.width(8.dp))
                        AppIcon(IconKind.STAR, MaterialTheme.colorScheme.primary, size = 16.dp)
                    }
                    if (chat.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Badge(
                            t(language, "Disematkan", "Pinned"),
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        chatKindIcon(chat.kind),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 16.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append(chatKindLabel(controller, chat.kind))
                            if (chat.lastMessageDate > 0) {
                                append("  •  ")
                                append(Format.date(chat.lastMessageDate, language))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (chat.unreadCount > 0) {
                Badge(
                    chat.unreadCount.toString(),
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(10.dp))
            }
            IconActionButton(
                icon = IconKind.MORE,
                contentDescription = t(language, "Opsi chat", "Chat options"),
                onClick = { showOptions = true },
                container = Color.Transparent
            )
        }
    }

    if (showOptions) {
        AlertDialog(
            onDismissRequest = { showOptions = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(displayTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    SurfaceOptionRow(IconKind.PLAY, t(language, "Buka video", "Open videos")) {
                        showOptions = false
                        onClick()
                    }
                    SurfaceOptionRow(
                        IconKind.STAR,
                        if (chat.isFavorite) t(language, "Hapus dari favorit", "Remove from favorites")
                        else t(language, "Tambah ke favorit", "Add to favorites")
                    ) {
                        controller.prefs.setFavorite(chat.id, !chat.isFavorite)
                        TdManager.publishChats()
                        controller.bump()
                        showOptions = false
                    }
                    if (showUnhide || chat.isHidden) {
                        SurfaceOptionRow(
                            IconKind.EYE_OFF,
                            t(language, "Tampilkan lagi", "Unhide chat")
                        ) {
                            controller.prefs.setHidden(chat.id, false)
                            TdManager.publishChats()
                            controller.bump()
                            showOptions = false
                        }
                    } else {
                        SurfaceOptionRow(
                            IconKind.EYE_OFF,
                            t(language, "Sembunyikan chat", "Hide chat")
                        ) {
                            controller.prefs.setHidden(chat.id, true)
                            TdManager.publishChats()
                            controller.bump()
                            controller.showToast(
                                t(
                                    language,
                                    "Chat disembunyikan. Buka lewat filter Tersembunyi / Pengaturan.",
                                    "Chat hidden. Open it via the Hidden filter / Settings."
                                )
                            )
                            showOptions = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOptions = false }) {
                    Text(
                        stringsFor(language).cancel,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
    }
}

// ------------------------------------------------------------------- Pustaka
private enum class LibraryTab { FAVORITES, WATCHLIST, HISTORY, CHAT_FAVORITES }

@Composable
fun LibraryScreen(
    controller: AppController,
    onPlayVideo: (List<VideoItem>, Int) -> Unit,
    onOpenChat: (ChatItem) -> Unit
) {
    val language = controller.language
    var tab by remember { mutableStateOf(LibraryTab.FAVORITES) }
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick
    val chats by TdManager.chats.collectAsState()
    val favoriteChats = chats.filter { it.isFavorite && !it.isHidden }

    val videos = when (tab) {
        LibraryTab.FAVORITES -> controller.prefs.favoriteVideos()
        LibraryTab.WATCHLIST -> controller.prefs.watchlist()
        LibraryTab.HISTORY -> controller.prefs.history()
        LibraryTab.CHAT_FAVORITES -> emptyList()
    }.filterNot { controller.prefs.hiddenChatIds().contains(it.chatId) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp,
                vertical = if (controller.isTv) 28.dp else 16.dp
            )
        ) {
            Text(
                t(language, "Pustaka saya", "My library"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(16.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    FilterChip(
                        t(language, "Favorit video", "Video favorites"),
                        tab == LibraryTab.FAVORITES, { tab = LibraryTab.FAVORITES },
                        icon = IconKind.HEART
                    )
                }
                item {
                    FilterChip(
                        t(language, "Tonton nanti", "Watch later"),
                        tab == LibraryTab.WATCHLIST, { tab = LibraryTab.WATCHLIST },
                        icon = IconKind.BOOKMARK
                    )
                }
                item {
                    FilterChip(
                        t(language, "Riwayat", "History"),
                        tab == LibraryTab.HISTORY, { tab = LibraryTab.HISTORY },
                        icon = IconKind.HISTORY
                    )
                }
                item {
                    FilterChip(
                        t(language, "Chat favorit", "Favorite chats"),
                        tab == LibraryTab.CHAT_FAVORITES, { tab = LibraryTab.CHAT_FAVORITES },
                        icon = IconKind.STAR
                    )
                }
            }
            if (tab == LibraryTab.HISTORY && videos.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SecondaryButton(
                    text = t(language, "Hapus riwayat", "Clear history"),
                    icon = IconKind.TRASH,
                    onClick = {
                        controller.prefs.clearHistory()
                        controller.bump()
                    }
                )
            }
        }

        if (tab == LibraryTab.CHAT_FAVORITES) {
            if (favoriteChats.isEmpty()) {
                EmptyState(
                    title = t(language, "Belum ada chat favorit", "No favorite chats yet"),
                    hint = t(
                        language,
                        "Tandai chat sebagai favorit dari menu opsi di Beranda.",
                        "Mark chats as favorites from their options menu on Home."
                    ),
                    icon = IconKind.STAR
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        horizontal = if (controller.isTv) 48.dp else 16.dp,
                        vertical = 6.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favoriteChats, key = { it.id }) { chat ->
                        ChatRow(controller, chat, onClick = { onOpenChat(chat) })
                    }
                }
            }
        } else if (videos.isEmpty()) {
            EmptyState(
                title = when (tab) {
                    LibraryTab.FAVORITES -> t(language, "Belum ada video favorit", "No favorite videos yet")
                    LibraryTab.WATCHLIST -> t(language, "Daftar tonton nanti kosong", "Watch later is empty")
                    else -> t(language, "Riwayat masih kosong", "History is empty")
                },
                hint = t(
                    language,
                    "Gunakan menu opsi (⋮) pada video untuk menyimpannya di sini.",
                    "Use a video's options menu (⋮) to save it here."
                ),
                icon = IconKind.BOOKMARK
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(controller.gridCardDp.dp),
                contentPadding = PaddingValues(
                    horizontal = if (controller.isTv) 48.dp else 16.dp,
                    vertical = 6.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(videos, key = { it.key }) { video ->
                    VideoCard(
                        controller = controller,
                        video = video,
                        showChatTitle = true,
                        onClick = { onPlayVideo(videos, videos.indexOf(video)) }
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Pencarian
@Composable
fun SearchScreen(
    controller: AppController,
    onOpenChat: (ChatItem) -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val chats by TdManager.chats.collectAsState()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var nextOffset by remember { mutableStateOf("") }
    var total by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val searchColumns = gridColumnsFor(
        LocalConfiguration.current.screenWidthDp, controller.isTv
    )

    fun runSearch(append: Boolean) {
        if (query.isBlank() || searching) return
        searching = true
        error = null
        scope.launch {
            runCatching {
                TdManager.searchGlobalVideos(
                    query.trim(), if (append) nextOffset else "", limit = 40
                )
            }.onSuccess { page ->
                val visiblePage = page.videos.filterNot {
                    controller.prefs.hiddenChatIds().contains(it.chatId)
                }
                results = if (append) {
                    (results + visiblePage).distinctBy { it.key }
                } else visiblePage
                nextOffset = page.nextOffset
                total = page.total
                searched = true
            }.onFailure {
                error = humanError(it, strings)
                searched = true
            }
            searching = false
        }
    }

    val matchingChats = if (query.isBlank()) emptyList()
    else chats.filter { !it.isHidden && it.title.contains(query.trim(), ignoreCase = true) }
        .take(8)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp,
                vertical = if (controller.isTv) 28.dp else 16.dp
            )
        ) {
            Text(
                strings.searchVideos,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = strings.searchVideosHint,
                    modifier = Modifier.weight(1f),
                    onSearch = { runSearch(false) }
                )
                PrimaryButton(
                    text = strings.search,
                    icon = IconKind.SEARCH,
                    enabled = query.isNotBlank() && !searching,
                    onClick = { runSearch(false) }
                )
            }
            if (searched && !searching) {
                Spacer(Modifier.height(12.dp))
                Text(
                    t(
                        language,
                        "${results.size} dari $total video ditemukan",
                        "${results.size} of $total videos found"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    error!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        when {
            searching && results.isEmpty() -> LoadingState(strings.loadingVideos)
            !searched -> EmptyState(
                title = t(language, "Cari video di semua chat", "Search videos across chats"),
                hint = t(
                    language,
                    "Ketik kata kunci judul/caption, lalu tekan Cari.",
                    "Type a title/caption keyword, then press Search."
                ),
                icon = IconKind.SEARCH
            )
            results.isEmpty() && matchingChats.isEmpty() -> EmptyState(
                title = strings.searchNoResults,
                hint = t(language, "Coba kata kunci lain.", "Try another keyword."),
                icon = IconKind.SEARCH
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = if (controller.isTv) 48.dp else 16.dp,
                    vertical = 6.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (matchingChats.isNotEmpty()) {
                    item {
                        SectionTitle(
                            t(language, "Chat yang cocok", "Matching chats"),
                            icon = IconKind.GROUP
                        )
                    }
                    items(matchingChats, key = { "chat-${it.id}" }) { chat ->
                        ChatRow(controller, chat, onClick = { onOpenChat(chat) })
                    }
                    item {
                        SectionTitle(strings.searchVideos, icon = IconKind.VIDEO)
                    }
                }
                // Grid video sebagai baris-baris agar bisa digabung dengan daftar chat.
                val columns = searchColumns
                items(results.chunked(columns), key = { row -> row.first().key }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { video ->
                            Box(modifier = Modifier.weight(1f)) {
                                VideoCard(
                                    controller = controller,
                                    video = video,
                                    showChatTitle = true,
                                    onClick = { onPlayVideo(results, results.indexOf(video)) }
                                )
                            }
                        }
                        repeat(columns - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (nextOffset.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            SecondaryButton(
                                text = if (searching) strings.waitingTelegram else strings.loadMore,
                                icon = IconKind.PLUS,
                                enabled = !searching,
                                onClick = { runSearch(true) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------- Unduhan
@Composable
fun DownloadsScreen(
    controller: AppController,
    onPlayVideo: (List<VideoItem>, Int) -> Unit
) {
    val language = controller.language
    val downloads by TdManager.downloads.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp,
                vertical = if (controller.isTv) 28.dp else 16.dp
            )
        ) {
            Text(
                t(language, "Unduhan & offline", "Downloads & offline"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                t(
                    language,
                    "Video yang diunduh penuh bisa diputar tanpa menunggu streaming dan dibuka di pemutar eksternal.",
                    "Fully downloaded videos play without streaming waits and can open in an external player."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (downloads.isEmpty()) {
            EmptyState(
                title = t(language, "Belum ada unduhan", "No downloads yet"),
                hint = t(
                    language,
                    "Pilih “Unduh untuk offline” pada menu opsi video.",
                    "Choose “Download for offline” from a video's options menu."
                ),
                icon = IconKind.DOWNLOAD
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = if (controller.isTv) 48.dp else 16.dp,
                    vertical = 6.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(downloads, key = { it.key }) { entry ->
                    val video = entry.video
                    FocusableCard(
                        onClick = {
                            val queue = downloads.map { it.video }
                            onPlayVideo(queue, queue.indexOf(video).coerceAtLeast(0))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(if (controller.isTv) 220.dp else 150.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                RemoteThumbnail(
                                    fileId = video.thumbnailFileId,
                                    miniThumbnail = video.miniThumbnail,
                                    contentDescription = video.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    video.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    buildString {
                                        append(
                                            when (entry.status) {
                                                DownloadStatus.DONE ->
                                                    t(language, "Selesai • siap offline", "Done • ready offline")
                                                DownloadStatus.DOWNLOADING ->
                                                    t(language, "Mengunduh ${entry.percent}%", "Downloading ${entry.percent}%")
                                                DownloadStatus.QUEUED ->
                                                    t(language, "Menunggu", "Queued")
                                                DownloadStatus.CANCELLED ->
                                                    t(language, "Dibatalkan", "Cancelled")
                                                DownloadStatus.FAILED ->
                                                    t(language, "Gagal", "Failed")
                                            }
                                        )
                                        append("  •  ")
                                        append(Format.fileSize(entry.downloadedBytes))
                                        append(" / ")
                                        append(Format.fileSize(video.sizeBytes))
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { entry.percent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (entry.status == DownloadStatus.DOWNLOADING ||
                                        entry.status == DownloadStatus.QUEUED
                                    ) {
                                        SecondaryButton(
                                            text = stringsFor(language).cancel,
                                            icon = IconKind.CLOSE,
                                            onClick = { TdManager.cancelDownloadEntry(entry) }
                                        )
                                    }
                                    if (entry.status == DownloadStatus.CANCELLED ||
                                        entry.status == DownloadStatus.FAILED
                                    ) {
                                        SecondaryButton(
                                            text = t(language, "Unduh lagi", "Download again"),
                                            icon = IconKind.DOWNLOAD,
                                            onClick = {
                                                TdManager.removeDownloadEntry(entry, false)
                                                TdManager.startDownload(video)
                                            }
                                        )
                                    }
                                    if (entry.status == DownloadStatus.DONE) {
                                        SecondaryButton(
                                            text = t(language, "Pemutar eksternal", "External player"),
                                            icon = IconKind.EXTERNAL,
                                            onClick = {
                                                scope.launch {
                                                    openExternalPlayer(controller, context, video)
                                                }
                                            }
                                        )
                                    }
                                    SecondaryButton(
                                        text = t(language, "Hapus", "Delete"),
                                        icon = IconKind.TRASH,
                                        onClick = {
                                            TdManager.removeDownloadEntry(entry, deleteFile = true)
                                            controller.showToast(
                                                t(language, "Unduhan dihapus dari perangkat.", "Download removed from device.")
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------- Chat tersembunyi
@Composable
fun HiddenChatsScreen(
    controller: AppController,
    onBack: () -> Unit,
    onOpenChat: (ChatItem) -> Unit
) {
    val language = controller.language
    val chats by TdManager.chats.collectAsState()
    val hidden = chats.filter { it.isHidden }
    val needsPin = controller.prefs.hasPin && !controller.pinUnlocked

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp,
                vertical = 22.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconActionButton(
                icon = IconKind.BACK,
                contentDescription = stringsFor(language).back,
                onClick = onBack
            )
            Spacer(Modifier.width(14.dp))
            Text(
                t(language, "Chat tersembunyi", "Hidden chats"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        when {
            needsPin -> PinGate(controller = controller)
            hidden.isEmpty() -> EmptyState(
                title = t(language, "Tidak ada chat tersembunyi", "No hidden chats"),
                hint = t(
                    language,
                    "Sembunyikan chat dari menu opsinya di Beranda.",
                    "Hide a chat from its options menu on Home."
                ),
                icon = IconKind.EYE_OFF
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = if (controller.isTv) 48.dp else 16.dp,
                    vertical = 6.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(hidden, key = { it.id }) { chat ->
                    ChatRow(
                        controller = controller,
                        chat = chat,
                        onClick = { onOpenChat(chat) },
                        showUnhide = true
                    )
                }
            }
        }
    }
}

@Composable
fun PinGate(controller: AppController, onUnlocked: (() -> Unit)? = null) {
    val language = controller.language
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(18.dp)
        ) {
            AppIcon(IconKind.LOCK, MaterialTheme.colorScheme.primary, size = 40.dp)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            t(language, "Masukkan PIN aplikasi", "Enter app PIN"),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
            label = { Text("PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.width(280.dp),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            text = t(language, "Buka", "Unlock"),
            icon = IconKind.UNLOCK,
            enabled = pin.length >= 4,
            onClick = {
                if (controller.prefs.checkPin(pin)) {
                    controller.pinUnlocked = true
                    error = null
                    onUnlocked?.invoke()
                } else {
                    error = t(language, "PIN salah. Coba lagi.", "Wrong PIN. Try again.")
                    pin = ""
                }
            }
        )
    }
}
