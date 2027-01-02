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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.awd.telescreen.data.AudioItem
import com.awd.telescreen.data.ChatItem
import com.awd.telescreen.data.ChatKind
import com.awd.telescreen.data.PhotoItem
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.launch

private enum class MediaTab { VIDEO, PHOTO, AUDIO }
private enum class VideoSort { NEWEST, OLDEST, LARGEST, SMALLEST, LONGEST, SHORTEST }

@Composable
fun ChatScreen(
    controller: AppController,
    chat: ChatItem,
    onBack: () -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit,
    onOpenPhotos: (List<PhotoItem>, Int) -> Unit,
    onOpenAudios: (List<AudioItem>, Int) -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val scope = rememberCoroutineScope()
    var tab by remember(chat.id) { mutableStateOf(MediaTab.VIDEO) }
    var query by remember(chat.id) { mutableStateOf("") }
    var appliedQuery by remember(chat.id) { mutableStateOf("") }

    var videos by remember(chat.id) { mutableStateOf<List<VideoItem>>(emptyList()) }
    var nextVideoFrom by remember(chat.id) { mutableStateOf(0L) }
    var nextDocFrom by remember(chat.id) { mutableStateOf(0L) }
    var videoTotal by remember(chat.id) { mutableStateOf(0) }
    var photos by remember(chat.id) { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var nextPhotoFrom by remember(chat.id) { mutableStateOf(0L) }
    var audios by remember(chat.id) { mutableStateOf<List<AudioItem>>(emptyList()) }
    var nextAudioFrom by remember(chat.id) { mutableStateOf(0L) }

    var loading by remember(chat.id) { mutableStateOf(true) }
    var loadingMore by remember(chat.id) { mutableStateOf(false) }
    var error by remember(chat.id) { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(VideoSort.NEWEST) }
    var onlyStreaming by remember { mutableStateOf(false) }
    var onlyUnwatched by remember { mutableStateOf(false) }
    var minHeight by remember { mutableStateOf(0) }
    var showSortDialog by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick

    fun loadVideos(reset: Boolean) {
        if (loadingMore) return
        if (reset) loading = true else loadingMore = true
        error = null
        scope.launch {
            runCatching {
                // Stream yang cursor-nya sudah 0 (habis) tidak dicari lagi;
                // mencarinya dari 0 membuat pagination berputar selamanya.
                val videoPage = if (reset || nextVideoFrom != 0L) {
                    TdManager.searchChatVideos(
                        chat.id, appliedQuery, if (reset) 0 else nextVideoFrom, limit = 40
                    )
                } else {
                    TdManager.VideoPage(emptyList(), 0, videoTotal)
                }
                val docPage = if (reset || nextDocFrom != 0L) {
                    runCatching {
                        TdManager.searchChatDocumentVideos(
                            chat.id, appliedQuery, if (reset) 0 else nextDocFrom, limit = 40
                        )
                    }.getOrNull()
                } else null
                Triple(videoPage, docPage, videoPage.total)
            }.onSuccess { (videoPage, docPage, total) ->
                val merged = (if (reset) emptyList() else videos) +
                    videoPage.videos + (docPage?.videos ?: emptyList())
                videos = merged.distinctBy { it.key }
                    .sortedByDescending { it.dateEpochSeconds }
                nextVideoFrom = videoPage.nextFromMessageId
                nextDocFrom = docPage?.nextFromMessageId ?: 0
                videoTotal = total
            }.onFailure { error = humanError(it, strings) }
            loading = false
            loadingMore = false
        }
    }

    fun loadPhotos(reset: Boolean) {
        if (loadingMore) return
        if (reset) loading = true else loadingMore = true
        error = null
        scope.launch {
            runCatching {
                TdManager.searchChatPhotos(
                    chat.id, appliedQuery, if (reset) 0 else nextPhotoFrom, limit = 40
                )
            }.onSuccess { page ->
                photos = ((if (reset) emptyList() else photos) + page.photos)
                    .distinctBy { it.key }
                    .sortedByDescending { it.dateEpochSeconds }
                nextPhotoFrom = page.nextFromMessageId
            }.onFailure { error = humanError(it, strings) }
            loading = false
            loadingMore = false
        }
    }

    fun loadAudios(reset: Boolean) {
        if (loadingMore) return
        if (reset) loading = true else loadingMore = true
        error = null
        scope.launch {
            runCatching {
                TdManager.searchChatAudios(
                    chat.id, appliedQuery, if (reset) 0 else nextAudioFrom, limit = 40
                )
            }.onSuccess { page ->
                audios = ((if (reset) emptyList() else audios) + page.audios)
                    .distinctBy { it.key }
                    .sortedByDescending { it.dateEpochSeconds }
                nextAudioFrom = page.nextFromMessageId
            }.onFailure { error = humanError(it, strings) }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(chat.id, tab, appliedQuery) {
        when (tab) {
            MediaTab.VIDEO -> loadVideos(reset = true)
            MediaTab.PHOTO -> loadPhotos(reset = true)
            MediaTab.AUDIO -> loadAudios(reset = true)
        }
    }

    val displayedVideos = remember(videos, sort, onlyStreaming, onlyUnwatched, minHeight, controller.refreshTick) {
        var list = videos
        if (onlyStreaming) list = list.filter { it.supportsStreaming && !it.isDocument }
        if (onlyUnwatched) list = list.filter { !controller.prefs.isWatched(it.key) }
        if (minHeight > 0) list = list.filter { it.height >= minHeight }
        when (sort) {
            VideoSort.NEWEST -> list.sortedByDescending { it.dateEpochSeconds }
            VideoSort.OLDEST -> list.sortedBy { it.dateEpochSeconds }
            VideoSort.LARGEST -> list.sortedByDescending { it.sizeBytes }
            VideoSort.SMALLEST -> list.sortedBy { it.sizeBytes }
            VideoSort.LONGEST -> list.sortedByDescending { it.durationSeconds }
            VideoSort.SHORTEST -> list.sortedBy { it.durationSeconds }
        }
    }

    val displayTitle = if (chat.kind == ChatKind.SAVED) strings.savedMessages
    else chat.title.ifBlank { "Telegram" }

    Column(modifier = Modifier.fillMaxSize()) {
        // Kepala chat
        Row(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp,
                vertical = if (controller.isTv) 24.dp else 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconActionButton(
                icon = IconKind.BACK,
                contentDescription = strings.back,
                onClick = onBack
            )
            Spacer(Modifier.width(14.dp))
            AvatarImage(
                fileId = chat.photoFileId,
                miniThumbnail = chat.miniThumbnail,
                title = displayTitle,
                size = if (controller.isTv) 56.dp else 44.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(chatKindLabel(controller, chat.kind))
                        if (tab == MediaTab.VIDEO && videoTotal > 0) {
                            append("  •  $videoTotal ${strings.videosInChat}")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconActionButton(
                icon = IconKind.STAR,
                contentDescription = strings.favorites,
                tint = if (chat.isFavorite) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurface,
                onClick = {
                    controller.prefs.setFavorite(chat.id, !chat.isFavorite)
                    TdManager.publishChats()
                    controller.bump()
                }
            )
        }

        Column(
            modifier = Modifier.padding(
                horizontal = if (controller.isTv) 48.dp else 16.dp
            )
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = t(language, "Cari di chat ini…", "Search in this chat…"),
                    modifier = Modifier.weight(1f),
                    onSearch = { appliedQuery = query.trim() }
                )
                PrimaryButton(
                    text = strings.search,
                    icon = IconKind.SEARCH,
                    onClick = { appliedQuery = query.trim() }
                )
            }
            Spacer(Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    FilterChip(
                        t(language, "Video", "Videos"), tab == MediaTab.VIDEO,
                        { tab = MediaTab.VIDEO }, icon = IconKind.VIDEO
                    )
                }
                item {
                    FilterChip(
                        t(language, "Foto", "Photos"), tab == MediaTab.PHOTO,
                        { tab = MediaTab.PHOTO }, icon = IconKind.PHOTO
                    )
                }
                item {
                    FilterChip(
                        t(language, "Audio", "Audio"), tab == MediaTab.AUDIO,
                        { tab = MediaTab.AUDIO }, icon = IconKind.AUDIO
                    )
                }
                if (tab == MediaTab.VIDEO) {
                    item {
                        FilterChip(
                            t(language, "Urutkan", "Sort"), false,
                            { showSortDialog = true }, icon = IconKind.SORT
                        )
                    }
                    item {
                        FilterChip(
                            t(language, "Hanya streaming", "Streaming only"), onlyStreaming,
                            { onlyStreaming = !onlyStreaming }, icon = IconKind.PLAY
                        )
                    }
                    item {
                        FilterChip(
                            t(language, "Belum ditonton", "Unwatched"), onlyUnwatched,
                            { onlyUnwatched = !onlyUnwatched }, icon = IconKind.EYE_OFF
                        )
                    }
                    item {
                        FilterChip(
                            when (minHeight) {
                                720 -> "≥720p"
                                1080 -> "≥1080p"
                                else -> t(language, "Resolusi", "Resolution")
                            },
                            minHeight > 0,
                            {
                                minHeight = when (minHeight) {
                                    0 -> 720
                                    720 -> 1080
                                    else -> 0
                                }
                            },
                            icon = IconKind.ASPECT
                        )
                    }
                }
            }
            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = strings.retry,
                        icon = IconKind.REFRESH,
                        onClick = {
                            when (tab) {
                                MediaTab.VIDEO -> loadVideos(true)
                                MediaTab.PHOTO -> loadPhotos(true)
                                MediaTab.AUDIO -> loadAudios(true)
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        when (tab) {
            MediaTab.VIDEO -> {
                when {
                    loading && videos.isEmpty() -> LoadingState(strings.loadingVideos)
                    displayedVideos.isEmpty() -> EmptyState(
                        title = strings.noVideos,
                        hint = if (appliedQuery.isNotBlank()) strings.searchNoResults
                        else strings.noVideosHint,
                        icon = IconKind.VIDEO
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(controller.gridCardDp.dp),
                        contentPadding = PaddingValues(
                            horizontal = if (controller.isTv) 48.dp else 16.dp,
                            vertical = 4.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayedVideos, key = { it.key }) { video ->
                            VideoCard(
                                controller = controller,
                                video = video,
                                onClick = {
                                    onPlayVideo(
                                        displayedVideos,
                                        displayedVideos.indexOf(video)
                                    )
                                }
                            )
                        }
                        if (nextVideoFrom != 0L || nextDocFrom != 0L) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SecondaryButton(
                                        text = if (loadingMore) strings.waitingTelegram
                                        else strings.loadMore,
                                        icon = IconKind.PLUS,
                                        enabled = !loadingMore,
                                        onClick = { loadVideos(reset = false) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            MediaTab.PHOTO -> {
                when {
                    loading && photos.isEmpty() -> LoadingState(
                        t(language, "Memuat foto…", "Loading photos…")
                    )
                    photos.isEmpty() -> EmptyState(
                        title = t(language, "Tidak ada foto di sini", "No photos here"),
                        hint = strings.noVideosHint,
                        icon = IconKind.PHOTO
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(if (controller.isTv) 220.dp else 150.dp),
                        contentPadding = PaddingValues(
                            horizontal = if (controller.isTv) 48.dp else 16.dp,
                            vertical = 4.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(photos, key = { it.key }) { photo ->
                            FocusableCard(
                                onClick = { onOpenPhotos(photos, photos.indexOf(photo)) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                ) {
                                    RemoteThumbnail(
                                        fileId = photo.thumbnailFileId ?: photo.fileId,
                                        miniThumbnail = photo.miniThumbnail,
                                        contentDescription = photo.caption,
                                        modifier = Modifier.fillMaxSize(),
                                        placeholderIcon = IconKind.PHOTO
                                    )
                                    if (photo.caption.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.65f)
                                                        ),
                                                        startY = 160f
                                                    )
                                                )
                                        )
                                        Text(
                                            photo.caption,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (nextPhotoFrom != 0L) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SecondaryButton(
                                        text = if (loadingMore) strings.waitingTelegram
                                        else strings.loadMore,
                                        icon = IconKind.PLUS,
                                        enabled = !loadingMore,
                                        onClick = { loadPhotos(reset = false) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            MediaTab.AUDIO -> {
                when {
                    loading && audios.isEmpty() -> LoadingState(
                        t(language, "Memuat audio…", "Loading audio…")
                    )
                    audios.isEmpty() -> EmptyState(
                        title = t(language, "Tidak ada audio di sini", "No audio here"),
                        hint = strings.noVideosHint,
                        icon = IconKind.AUDIO
                    )
                    else -> LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = if (controller.isTv) 48.dp else 16.dp,
                            vertical = 4.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(audios, key = { it.key }) { audio ->
                            FocusableCard(
                                onClick = { onOpenAudios(audios, audios.indexOf(audio)) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        RemoteThumbnail(
                                            fileId = audio.thumbnailFileId,
                                            miniThumbnail = audio.miniThumbnail,
                                            contentDescription = audio.title,
                                            modifier = Modifier.fillMaxSize(),
                                            placeholderIcon = IconKind.AUDIO
                                        )
                                    }
                                    Spacer(Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            audio.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            buildList {
                                                if (audio.performer.isNotBlank()) add(audio.performer)
                                                if (audio.durationSeconds > 0) {
                                                    add(Format.duration(audio.durationSeconds))
                                                }
                                                if (audio.sizeBytes > 0) {
                                                    add(Format.fileSize(audio.sizeBytes))
                                                }
                                            }.joinToString("  •  "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    AppIcon(
                                        IconKind.PLAY,
                                        MaterialTheme.colorScheme.primary,
                                        size = 30.dp
                                    )
                                }
                            }
                        }
                        if (nextAudioFrom != 0L) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SecondaryButton(
                                        text = if (loadingMore) strings.waitingTelegram
                                        else strings.loadMore,
                                        icon = IconKind.PLUS,
                                        enabled = !loadingMore,
                                        onClick = { loadAudios(reset = false) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(t(language, "Urutkan video", "Sort videos")) },
            text = {
                Column {
                    val options = listOf(
                        VideoSort.NEWEST to t(language, "Terbaru dulu", "Newest first"),
                        VideoSort.OLDEST to t(language, "Terlama dulu", "Oldest first"),
                        VideoSort.LARGEST to t(language, "Terbesar dulu", "Largest first"),
                        VideoSort.SMALLEST to t(language, "Terkecil dulu", "Smallest first"),
                        VideoSort.LONGEST to t(language, "Durasi terpanjang", "Longest duration"),
                        VideoSort.SHORTEST to t(language, "Durasi terpendek", "Shortest duration")
                    )
                    options.forEach { (value, label) ->
                        SurfaceOptionRow(
                            icon = if (sort == value) IconKind.CHECK else IconKind.SORT,
                            label = label
                        ) {
                            sort = value
                            showSortDialog = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSortDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}
