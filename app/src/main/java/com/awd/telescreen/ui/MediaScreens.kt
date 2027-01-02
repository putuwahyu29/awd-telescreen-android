package com.awd.telescreen.ui

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.awd.telescreen.data.AudioItem
import com.awd.telescreen.data.PhotoItem
import com.awd.telescreen.player.TdDataSourceFactory
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhotoViewerScreen(
    controller: AppController,
    photos: List<PhotoItem>,
    startIndex: Int,
    onBack: () -> Unit
) {
    val language = controller.language
    val strings = LocalStrings.current
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, photos.lastIndex),
        pageCount = { photos.size }
    )
    val scope = rememberCoroutineScope()
    val current = photos[pagerState.currentPage]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key.nativeKeyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        scope.launch {
                            val next = (pagerState.currentPage + 1).coerceAtMost(photos.lastIndex)
                            pagerState.animateScrollToPage(next)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        scope.launch {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            pagerState.animateScrollToPage(prev)
                        }
                        true
                    }
                    else -> false
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            PhotoPage(photo = photos[page])
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconActionButton(
                icon = IconKind.BACK,
                contentDescription = strings.back,
                onClick = onBack,
                tint = Color.White,
                container = Color.Black.copy(alpha = 0.5f)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    current.chatTitle.ifBlank { t(language, "Foto", "Photo") },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append("${pagerState.currentPage + 1} / ${photos.size}")
                        if (current.width > 0) append("  •  ${current.width}×${current.height}")
                        if (current.sizeBytes > 0) append("  •  ${Format.fileSize(current.sizeBytes)}")
                        if (current.dateEpochSeconds > 0) {
                            append("  •  ${Format.date(current.dateEpochSeconds, language)}")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            if (pagerState.currentPage > 0) {
                IconActionButton(
                    icon = IconKind.PREV,
                    contentDescription = t(language, "Foto sebelumnya", "Previous photo"),
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    },
                    tint = Color.White,
                    container = Color.Black.copy(alpha = 0.5f)
                )
                Spacer(Modifier.width(10.dp))
            }
            if (pagerState.currentPage < photos.lastIndex) {
                IconActionButton(
                    icon = IconKind.NEXT,
                    contentDescription = t(language, "Foto berikutnya", "Next photo"),
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    },
                    tint = Color.White,
                    container = Color.Black.copy(alpha = 0.5f)
                )
            }
        }

        if (current.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(18.dp)
            ) {
                Text(
                    current.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun PhotoPage(photo: PhotoItem) {
    var bitmap by remember(photo.key) {
        mutableStateOf<Bitmap?>(decodeMiniThumbnail(photo.miniThumbnail))
    }
    var loading by remember(photo.key) { mutableStateOf(true) }
    var scale by remember(photo.key) { mutableFloatStateOf(1f) }
    var offset by remember(photo.key) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale <= 1f) Offset.Zero else offset + panChange
    }

    LaunchedEffect(photo.key) {
        loading = true
        val path = TdManager.downloadFileFully(photo.fileId, priority = 16, timeoutMs = 60_000)
        if (path != null) {
            val decoded = withContext(Dispatchers.IO) { decodeBitmapFile(path, 2048) }
            if (decoded != null) bitmap = decoded
        }
        loading = false
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = photo.caption,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
                    .transformable(transformState),
                contentScale = ContentScale.Fit
            )
        }
        if (loading) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
}

@UnstableApi
@Composable
fun AudioPlayerScreen(
    controller: AppController,
    audios: List<AudioItem>,
    startIndex: Int,
    onBack: () -> Unit
) {
    val language = controller.language
    val strings = LocalStrings.current
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, audios.lastIndex)) }
    val audio = audios[currentIndex]
    var downloadPercent by remember(audio.key) { mutableIntStateOf(0) }

    val player = remember(audio.key) {
        val factory = TdDataSourceFactory(audio.fileId, audio.sizeBytes) { done, total ->
            downloadPercent = Format.percent(done, total)
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply {
                setMediaItem(
                    MediaItem.Builder()
                        .setUri("tdlib://file/${audio.fileId}")
                        .setMediaId(audio.key)
                        .build()
                )
                prepare()
                playWhenReady = true
            }
    }

    var isPlaying by remember(audio.key) { mutableStateOf(true) }
    var isBuffering by remember(audio.key) { mutableStateOf(true) }
    var positionMs by remember(audio.key) { mutableLongStateOf(0) }
    var durationMs by remember(audio.key) { mutableLongStateOf(audio.durationSeconds * 1000L) }
    var error by remember(audio.key) { mutableStateOf<String?>(null) }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (player.duration > 0) durationMs = player.duration
                if (state == Player.STATE_ENDED &&
                    controller.autoplayNext && currentIndex < audios.lastIndex
                ) {
                    currentIndex++
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                error = "${strings.playerErrorGeneric} (${e.errorCodeName})"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(500)
            if (scrubFraction == null) positionMs = player.currentPosition.coerceAtLeast(0)
            if (player.duration > 0) durationMs = player.duration
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = if (controller.isTv) 64.dp else 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconActionButton(
                icon = IconKind.BACK,
                contentDescription = strings.back,
                onClick = onBack
            )
            Spacer(Modifier.width(14.dp))
            Text(
                t(language, "Pemutar audio", "Audio player"),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(Modifier.height(30.dp))
        Box(
            modifier = Modifier
                .size(if (controller.isTv) 320.dp else 260.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
        ) {
            RemoteThumbnail(
                fileId = audio.thumbnailFileId,
                miniThumbnail = audio.miniThumbnail,
                contentDescription = audio.title,
                modifier = Modifier.fillMaxSize(),
                placeholderIcon = IconKind.AUDIO
            )
        }
        Spacer(Modifier.height(26.dp))
        Text(
            audio.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            buildList {
                if (audio.performer.isNotBlank()) add(audio.performer)
                if (audio.chatTitle.isNotBlank()) add(audio.chatTitle)
                add("${currentIndex + 1}/${audios.size}")
            }.joinToString("  •  "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (isBuffering && error == null) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    buildString {
                        append(strings.buffering)
                        if (downloadPercent in 1..99) {
                            append("  •  ")
                            append(strings.downloadingPercent.format(downloadPercent))
                        }
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (error != null) {
            Spacer(Modifier.height(16.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        val fraction = when {
            scrubFraction != null -> scrubFraction!!
            durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            else -> 0f
        }
        Slider(
            value = fraction,
            onValueChange = { scrubFraction = it },
            onValueChangeFinished = {
                val target = scrubFraction
                if (target != null && durationMs > 0) {
                    player.seekTo((target * durationMs).toLong())
                }
                scrubFraction = null
            },
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                Format.durationMs(positionMs),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                Format.durationMs(durationMs),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconActionButton(
                icon = IconKind.PREV,
                contentDescription = t(language, "Audio sebelumnya", "Previous audio"),
                onClick = { if (currentIndex > 0) currentIndex-- },
                tint = if (currentIndex > 0) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                size = 58.dp, iconSize = 30.dp
            )
            Spacer(Modifier.width(20.dp))
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                IconActionButton(
                    icon = if (isPlaying) IconKind.PAUSE else IconKind.PLAY,
                    contentDescription = if (isPlaying) "Pause" else strings.play,
                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                    tint = MaterialTheme.colorScheme.onPrimary,
                    container = Color.Transparent,
                    size = 80.dp,
                    iconSize = 42.dp
                )
            }
            Spacer(Modifier.width(20.dp))
            IconActionButton(
                icon = IconKind.NEXT,
                contentDescription = t(language, "Audio berikutnya", "Next audio"),
                onClick = { if (currentIndex < audios.lastIndex) currentIndex++ },
                tint = if (currentIndex < audios.lastIndex) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                size = 58.dp, iconSize = 30.dp
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}
