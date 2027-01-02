package com.awd.telescreen.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.StatFs
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.awd.telescreen.MainActivity
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.data.WatchProgress
import com.awd.telescreen.player.TdDataSource
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/** DataSource yang mengarahkan skema tdlib:// ke TDLib dan lainnya (subtitle file) ke bawaan. */
@UnstableApi
private class RoutingDataSource(
    private val context: Context,
    private val fileId: Int,
    private val expectedSize: Long,
    private val onProgress: (Long, Long) -> Unit
) : DataSource {
    private var delegate: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val created: DataSource = if (dataSpec.uri.scheme == "tdlib") {
            TdDataSource(fileId, expectedSize, onProgress)
        } else {
            DefaultDataSource(context, true)
        }
        listeners.forEach { created.addTransferListener(it) }
        delegate = created
        return created.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = delegate?.uri

    override fun close() {
        delegate?.close()
        delegate = null
    }
}

@UnstableApi
private class RoutingDataSourceFactory(
    private val context: Context,
    private val fileId: Int,
    private val expectedSize: Long,
    private val onProgress: (Long, Long) -> Unit
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        RoutingDataSource(context, fileId, expectedSize, onProgress)
}

private enum class AspectMode { FIT, ZOOM, STRETCH }

@UnstableApi
@Composable
fun PlayerScreen(
    controller: AppController,
    queue: List<VideoItem>,
    startIndex: Int,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var currentIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, queue.lastIndex)) }
    val video = queue[currentIndex]
    val quality = remember(video.key, controller.dataSaver) {
        video.playbackFile(controller.dataSaver)
    }
    var subtitlePath by remember(video.key) { mutableStateOf<String?>(null) }
    var downloadPercent by remember(video.key) { mutableIntStateOf(0) }
    var downloadedBytes by remember(video.key) { mutableLongStateOf(0) }

    val resumeMs = remember(video.key) {
        controller.prefs.progressFor(video.chatId, video.messageId)?.positionMs ?: 0L
    }
    var pendingSeekMs by remember(video.key) { mutableLongStateOf(resumeMs) }

    val player = remember(video.key, quality.fileId, subtitlePath) {
        val factory = RoutingDataSourceFactory(context, quality.fileId, quality.sizeBytes) { done, total ->
            downloadedBytes = done
            downloadPercent = Format.percent(done, total)
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply {
                val itemBuilder = MediaItem.Builder()
                    .setUri("tdlib://file/${quality.fileId}")
                    .setMediaId(video.key)
                if (video.mimeType.isNotBlank() && !video.isDocument) {
                    itemBuilder.setMimeType(video.mimeType)
                }
                if (subtitlePath != null) {
                    itemBuilder.setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(
                                Uri.fromFile(File(subtitlePath!!))
                            )
                                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                                .setLanguage(if (language == "en") "en" else "id")
                                .setLabel(
                                    t(language, "Subtitle eksternal (.srt)", "External subtitle (.srt)")
                                )
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                }
                setMediaItem(itemBuilder.build())
                setPlaybackSpeed(controller.prefs.playerPrefs(video.key).speed)
                prepare()
                if (pendingSeekMs > 0) seekTo(pendingSeekMs)
                playWhenReady = true
            }
    }

    var isPlaying by remember(video.key) { mutableStateOf(true) }
    var isBuffering by remember(video.key) { mutableStateOf(true) }
    var positionMs by remember(video.key) { mutableLongStateOf(resumeMs) }
    var durationMs by remember(video.key) {
        mutableLongStateOf(video.durationSeconds * 1000L)
    }
    var playerError by remember(video.key) { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var speed by remember(video.key) {
        mutableFloatStateOf(controller.prefs.playerPrefs(video.key).speed)
    }
    var sleepMinutes by remember { mutableIntStateOf(0) } // 0=mati, -1=akhir video
    var gestureFeedback by remember { mutableStateOf<String?>(null) }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showStorageWarning by remember(video.key) { mutableStateOf(false) }
    val playFocus = remember { FocusRequester() }

    fun saveProgress() {
        val pos = player.currentPosition
        val dur = if (player.duration > 0) player.duration else durationMs
        if (dur > 0) {
            controller.prefs.saveProgress(WatchProgress.from(video, pos, dur))
            if (pos > dur * 0.9) controller.prefs.markWatched(video.key)
            controller.bump()
        }
    }

    fun goTo(index: Int) {
        if (index !in queue.indices) return
        saveProgress()
        pendingSeekMs = controller.prefs
            .progressFor(queue[index].chatId, queue[index].messageId)?.positionMs ?: 0L
        currentIndex = index
        controlsVisible = true
    }

    // Riwayat + peringatan ruang penyimpanan.
    LaunchedEffect(video.key) {
        controller.prefs.addHistory(video)
        controller.bump()
        if (video.sizeBytes > 0) {
            val file = TdManager.getFile(quality.fileId)
            val completed = file?.local?.isDownloadingCompleted == true
            if (!completed) {
                val available = runCatching {
                    StatFs(context.filesDir.absolutePath).availableBytes
                }.getOrDefault(Long.MAX_VALUE)
                if (available < video.sizeBytes) showStorageWarning = true
            }
        }
    }

    // Listener pemutar.
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) saveProgress()
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (player.duration > 0) durationMs = player.duration
                if (state == Player.STATE_ENDED) {
                    controller.prefs.markWatched(video.key)
                    controller.prefs.removeProgress(video.chatId, video.messageId)
                    controller.bump()
                    when {
                        sleepMinutes == -1 -> {
                            sleepMinutes = 0
                            controlsVisible = true
                            controller.showToast(
                                t(language, "Timer tidur: berhenti di akhir video.", "Sleep timer: stopped at end of video.")
                            )
                        }
                        controller.autoplayNext && currentIndex < queue.lastIndex -> {
                            goTo(currentIndex + 1)
                        }
                        else -> controlsVisible = true
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                        strings.playerErrorFormat
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
                        strings.playerErrorNetwork
                    else -> "${strings.playerErrorGeneric} (${error.errorCodeName})"
                }
                controlsVisible = true
            }

            override fun onTracksChanged(tracks: Tracks) {
                applySavedTracks(controller, player, video)
            }
        }
        player.addListener(listener)
        onDispose {
            saveProgress()
            player.removeListener(listener)
            player.release()
        }
    }

    // Posisi + statistik + simpan berkala.
    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            delay(500)
            tick++
            if (scrubFraction == null) positionMs = player.currentPosition.coerceAtLeast(0)
            if (player.duration > 0) durationMs = player.duration
            if (player.isPlaying) {
                if (tick % 10 == 0) {
                    controller.prefs.addWatchedMs(5_000)
                    saveProgress()
                }
                if (durationMs > 0 && positionMs > durationMs * 0.9) {
                    controller.prefs.markWatched(video.key)
                }
            }
        }
    }

    // Sembunyikan kontrol otomatis.
    LaunchedEffect(controlsVisible, isPlaying, locked) {
        if (controlsVisible && isPlaying && !locked) {
            delay(4_500)
            controlsVisible = false
        }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(900)
            gestureFeedback = null
        }
    }
    // Timer tidur.
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(sleepMinutes * 60_000L)
            player.pause()
            controlsVisible = true
            controller.showToast(t(language, "Timer tidur selesai.", "Sleep timer finished."))
            sleepMinutes = 0
        }
    }

    // Layar tetap menyala, landscape + fullscreen di HP.
    DisposableEffect(Unit) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val previousOrientation = activity?.requestedOrientation
        if (!controller.isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (window != null) {
                val controllerInsets = WindowCompat.getInsetsController(window, window.decorView)
                controllerInsets.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controllerInsets.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!controller.isTv) {
                activity?.requestedOrientation =
                    previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                if (window != null) {
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    // PiP otomatis saat meninggalkan aplikasi (HP).
    DisposableEffect(player) {
        MainActivity.pipHandler = {
            if (!controller.isTv && player.isPlaying) {
                runCatching {
                    activity?.enterPictureInPictureMode(
                        PictureInPictureParams.Builder()
                            .setAspectRatio(Rational(16, 9))
                            .build()
                    )
                }
            }
        }
        onDispose { MainActivity.pipHandler = null }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = copySubtitleToCache(context, uri, video.key)
                if (copied != null) {
                    pendingSeekMs = player.currentPosition
                    subtitlePath = copied
                    controller.showToast(
                        t(language, "Subtitle eksternal dimuat.", "External subtitle loaded.")
                    )
                } else {
                    controller.showToast(
                        t(language, "Gagal membaca file subtitle.", "Couldn't read the subtitle file.")
                    )
                }
            }
        }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
        controlsVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key.nativeKeyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_MEDIA_PLAY,
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> { togglePlay(); true }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        player.seekForward(); controlsVisible = true; true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        player.seekBack(); controlsVisible = true; true
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        if (currentIndex < queue.lastIndex) goTo(currentIndex + 1); true
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        if (currentIndex > 0) goTo(currentIndex - 1); true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = when (aspectMode) {
                    AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Lapisan gesture (HP): ketuk, ketuk dua kali seek, geser kecerahan/volume.
        if (!controller.isTv && !locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(video.key) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2) {
                                    player.seekBack()
                                    gestureFeedback = "-10s"
                                } else {
                                    player.seekForward()
                                    gestureFeedback = "+10s"
                                }
                                controlsVisible = true
                            }
                        )
                    }
                    .pointerInput(video.key) {
                        var accumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accumulated = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                accumulated += dragAmount
                                val isLeft = change.position.x < size.width / 2
                                if (kotlin.math.abs(accumulated) > 24f) {
                                    val steps = (accumulated / 24f).toInt()
                                    accumulated -= steps * 24f
                                    if (isLeft) {
                                        adjustBrightness(activity, -steps)
                                        gestureFeedback =
                                            t(language, "Kecerahan", "Brightness") +
                                                " ${(currentBrightness(activity) * 100).toInt()}%"
                                    } else {
                                        adjustVolume(context, -steps)
                                        gestureFeedback =
                                            "Volume ${currentVolumePercent(context)}%"
                                    }
                                }
                                change.consume()
                            }
                        )
                    }
            )
        } else if (controller.isTv) {
            // Di TV, klik (bila ada) menampilkan kontrol; fokus D-pad yang utama.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(video.key) {
                        detectTapGestures(onTap = { controlsVisible = true })
                    }
            )
        }

        if (isBuffering && playerError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = buildString {
                        append(strings.buffering)
                        if (downloadPercent in 1..99) {
                            append("  •  ")
                            append(strings.downloadingPercent.format(downloadPercent))
                        }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
            }
        }

        if (gestureFeedback != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    gestureFeedback!!,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
            }
        }

        if (locked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            ) {
                IconActionButton(
                    icon = IconKind.UNLOCK,
                    contentDescription = t(language, "Buka kunci layar", "Unlock screen"),
                    onClick = {
                        locked = false
                        controlsVisible = true
                    },
                    tint = Color.White,
                    container = Color.Black.copy(alpha = 0.6f),
                    size = if (controller.isTv) 60.dp else 48.dp,
                    iconSize = if (controller.isTv) 30.dp else 24.dp
                )
            }
        } else if (controlsVisible) {
            // Gradasi atas/bawah untuk keterbacaan kontrol.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            )
            Column(modifier = Modifier.fillMaxSize()) {
                // Bar atas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconActionButton(
                        icon = IconKind.BACK,
                        contentDescription = strings.back,
                        onClick = {
                            saveProgress()
                            onBack()
                        },
                        tint = Color.White,
                        container = Color.Black.copy(alpha = 0.45f)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            video.title.ifBlank { strings.untitledVideo },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            buildString {
                                if (video.chatTitle.isNotBlank()) append(video.chatTitle)
                                if (queue.size > 1) {
                                    append("  •  ${currentIndex + 1}/${queue.size}")
                                }
                                if (quality.height > 0) {
                                    append("  •  ${Format.resolution(quality.width, quality.height)}")
                                }
                                if (controller.dataSaver && quality.fileId != video.fileId) {
                                    append("  •  ")
                                    append(t(language, "hemat data", "data saver"))
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                    if (downloadPercent in 1..99) {
                        Badge(
                            strings.downloadingPercent.format(downloadPercent),
                            Color.Black.copy(alpha = 0.6f), Color.White
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    IconActionButton(
                        icon = IconKind.QUEUE,
                        contentDescription = t(language, "Berikutnya", "Up next"),
                        onClick = { showQueueDialog = true },
                        tint = Color.White,
                        container = Color.Black.copy(alpha = 0.45f)
                    )
                    Spacer(Modifier.width(10.dp))
                    if (!controller.isTv) {
                        IconActionButton(
                            icon = IconKind.PIP,
                            contentDescription = "Picture-in-picture",
                            onClick = {
                                runCatching {
                                    activity?.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9))
                                            .build()
                                    )
                                }.onFailure {
                                    controller.showToast(
                                        t(language, "PiP tidak didukung perangkat ini.", "PiP isn't supported on this device.")
                                    )
                                }
                            },
                            tint = Color.White,
                            container = Color.Black.copy(alpha = 0.45f)
                        )
                        Spacer(Modifier.width(10.dp))
                        IconActionButton(
                            icon = IconKind.LOCK,
                            contentDescription = t(language, "Kunci layar sentuh", "Lock touch screen"),
                            onClick = {
                                locked = true
                                controlsVisible = false
                            },
                            tint = Color.White,
                            container = Color.Black.copy(alpha = 0.45f)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    IconActionButton(
                        icon = IconKind.MORE,
                        contentDescription = t(language, "Opsi lain", "More options"),
                        onClick = { showMoreDialog = true },
                        tint = Color.White,
                        container = Color.Black.copy(alpha = 0.45f)
                    )
                }

                Spacer(Modifier.weight(1f))

                // Bar bawah
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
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
                            controlsVisible = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${Format.durationMs(positionMs)} / ${Format.durationMs(durationMs)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (durationMs > positionMs) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "-${Format.durationMs(durationMs - positionMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        // Kecepatan, rasio, audio, subtitle, timer tidur
                        TextButton(onClick = { showSpeedDialog = true }) {
                            Text(
                                "${trimSpeed(speed)}x",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        IconActionButton(
                            icon = IconKind.ASPECT,
                            contentDescription = t(language, "Rasio aspek", "Aspect ratio"),
                            onClick = {
                                aspectMode = when (aspectMode) {
                                    AspectMode.FIT -> AspectMode.ZOOM
                                    AspectMode.ZOOM -> AspectMode.STRETCH
                                    AspectMode.STRETCH -> AspectMode.FIT
                                }
                                gestureFeedback = when (aspectMode) {
                                    AspectMode.FIT -> t(language, "Rasio: pas (fit)", "Aspect: fit")
                                    AspectMode.ZOOM -> t(language, "Rasio: zoom", "Aspect: zoom")
                                    AspectMode.STRETCH -> t(language, "Rasio: regang (stretch)", "Aspect: stretch")
                                }
                                controlsVisible = true
                            },
                            tint = Color.White,
                            container = Color.Transparent
                        )
                        IconActionButton(
                            icon = IconKind.AUDIO,
                            contentDescription = strings.audioTrack,
                            onClick = { showAudioDialog = true },
                            tint = Color.White,
                            container = Color.Transparent
                        )
                        IconActionButton(
                            icon = IconKind.CC,
                            contentDescription = strings.subtitleTrack,
                            onClick = { showSubtitleDialog = true },
                            tint = Color.White,
                            container = Color.Transparent
                        )
                        IconActionButton(
                            icon = IconKind.MOON,
                            contentDescription = t(language, "Timer tidur", "Sleep timer"),
                            onClick = { showSleepDialog = true },
                            tint = if (sleepMinutes != 0) MaterialTheme.colorScheme.primary
                            else Color.White,
                            container = Color.Transparent
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconActionButton(
                            icon = IconKind.PREV,
                            contentDescription = t(language, "Video sebelumnya", "Previous video"),
                            onClick = { if (currentIndex > 0) goTo(currentIndex - 1) },
                            tint = if (currentIndex > 0) Color.White
                            else Color.White.copy(alpha = 0.35f),
                            container = Color.Black.copy(alpha = 0.45f),
                            size = if (controller.isTv) 56.dp else 48.dp, iconSize = if (controller.isTv) 28.dp else 24.dp
                        )
                        Spacer(Modifier.width(18.dp))
                        SeekButton(label = "-10", onClick = {
                            player.seekBack(); controlsVisible = true
                        })
                        Spacer(Modifier.width(18.dp))
                        Box(
                            modifier = Modifier
                                .size(if (controller.isTv) 76.dp else 64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            IconActionButton(
                                icon = if (isPlaying) IconKind.PAUSE else IconKind.PLAY,
                                contentDescription = if (isPlaying) "Pause" else strings.play,
                                onClick = { togglePlay() },
                                modifier = Modifier.focusRequester(playFocus),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                container = Color.Transparent,
                                size = if (controller.isTv) 76.dp else 64.dp,
                                iconSize = if (controller.isTv) 40.dp else 34.dp
                            )
                        }
                        Spacer(Modifier.width(18.dp))
                        SeekButton(label = "+10", onClick = {
                            player.seekForward(); controlsVisible = true
                        })
                        Spacer(Modifier.width(18.dp))
                        IconActionButton(
                            icon = IconKind.NEXT,
                            contentDescription = t(language, "Video berikutnya", "Next video"),
                            onClick = {
                                if (currentIndex < queue.lastIndex) goTo(currentIndex + 1)
                            },
                            tint = if (currentIndex < queue.lastIndex) Color.White
                            else Color.White.copy(alpha = 0.35f),
                            container = Color.Black.copy(alpha = 0.45f),
                            size = if (controller.isTv) 56.dp else 48.dp, iconSize = if (controller.isTv) 28.dp else 24.dp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            LaunchedEffect(Unit) {
                runCatching { playFocus.requestFocus() }
            }
        }

        if (playerError != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(26.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        strings.playerErrorTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        playerError!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrimaryButton(
                            text = strings.retry,
                            icon = IconKind.REFRESH,
                            onClick = {
                                playerError = null
                                pendingSeekMs = positionMs
                                player.prepare()
                                player.play()
                            }
                        )
                        if (currentIndex < queue.lastIndex) {
                            SecondaryButton(
                                text = t(language, "Video berikutnya", "Next video"),
                                icon = IconKind.NEXT,
                                onClick = { goTo(currentIndex + 1) }
                            )
                        }
                        SecondaryButton(
                            text = strings.back,
                            icon = IconKind.BACK,
                            onClick = onBack
                        )
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------- dialog-dialog
    if (showStorageWarning) {
        AlertDialog(
            onDismissRequest = { showStorageWarning = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(t(language, "Ruang penyimpanan kurang", "Low storage space"))
            },
            text = {
                Text(
                    t(
                        language,
                        "Ukuran video ini ${Format.fileSize(video.sizeBytes)} dan ruang kosong perangkat lebih kecil dari itu. Streaming tetap dicoba, tetapi unduhan mungkin terhenti. Bersihkan cache di Pengaturan bila perlu.",
                        "This video is ${Format.fileSize(video.sizeBytes)} and free space is smaller than that. Streaming will still be attempted, but the download may stall. Clear the cache in Settings if needed."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { showStorageWarning = false }) {
                    Text(t(language, "Tetap putar", "Play anyway"), color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showStorageWarning = false
                    onBack()
                }) {
                    Text(strings.back, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(strings.playbackSpeed) },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { value ->
                        SurfaceOptionRow(
                            icon = if (speed == value) IconKind.CHECK else IconKind.SPEED,
                            label = "${trimSpeed(value)}x"
                        ) {
                            speed = value
                            player.setPlaybackSpeed(value)
                            val prefs = controller.prefs.playerPrefs(video.key)
                            controller.prefs.savePlayerPrefs(video.key, prefs.copy(speed = value))
                            controller.prefs.defaultSpeed = value
                            showSpeedDialog = false
                            controlsVisible = true
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showAudioDialog) {
        TrackDialog(
            controller = controller,
            title = strings.audioTrack,
            tracks = collectTracks(player, C.TRACK_TYPE_AUDIO),
            onDismiss = { showAudioDialog = false },
            onSelect = { track ->
                applyTrackSelection(player, C.TRACK_TYPE_AUDIO, track)
                val prefs = controller.prefs.playerPrefs(video.key)
                controller.prefs.savePlayerPrefs(
                    video.key, prefs.copy(audioLanguage = track?.language ?: "")
                )
                showAudioDialog = false
                controlsVisible = true
            },
            allowOff = false
        )
    }

    if (showSubtitleDialog) {
        TrackDialog(
            controller = controller,
            title = strings.subtitleTrack,
            tracks = collectTracks(player, C.TRACK_TYPE_TEXT),
            onDismiss = { showSubtitleDialog = false },
            onSelect = { track ->
                applyTrackSelection(player, C.TRACK_TYPE_TEXT, track)
                val prefs = controller.prefs.playerPrefs(video.key)
                controller.prefs.savePlayerPrefs(
                    video.key,
                    prefs.copy(
                        subtitleLanguage = track?.language ?: "",
                        subtitlesOff = track == null
                    )
                )
                showSubtitleDialog = false
                controlsVisible = true
            },
            allowOff = true,
            extraActionLabel = t(
                language,
                "Pilih file subtitle .srt dari perangkat…",
                "Choose an .srt subtitle file from device…"
            ),
            onExtraAction = {
                showSubtitleDialog = false
                subtitlePicker.launch(arrayOf("*/*"))
            }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(t(language, "Timer tidur", "Sleep timer")) },
            text = {
                Column {
                    val options = listOf(
                        0 to t(language, "Mati", "Off"),
                        15 to t(language, "15 menit", "15 minutes"),
                        30 to t(language, "30 menit", "30 minutes"),
                        45 to t(language, "45 menit", "45 minutes"),
                        60 to t(language, "60 menit", "60 minutes"),
                        -1 to t(language, "Akhir video ini", "End of this video")
                    )
                    options.forEach { (value, label) ->
                        SurfaceOptionRow(
                            icon = if (sleepMinutes == value) IconKind.CHECK else IconKind.MOON,
                            label = label
                        ) {
                            sleepMinutes = value
                            showSleepDialog = false
                            controlsVisible = true
                            if (value != 0) {
                                controller.showToast(
                                    t(language, "Timer tidur aktif: $label", "Sleep timer on: $label")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = {
                Text(
                    t(language, "Berikutnya", "Up next") +
                        " (${currentIndex + 1}/${queue.size})"
                )
            },
            text = {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    itemsIndexed(queue, key = { _, item -> item.key }) { index, item ->
                        SurfaceOptionRow(
                            icon = if (index == currentIndex) IconKind.PLAY else IconKind.VIDEO,
                            label = buildString {
                                append("${index + 1}. ")
                                append(item.title.ifBlank { strings.untitledVideo })
                                if (item.durationSeconds > 0) {
                                    append("  •  ${Format.duration(item.durationSeconds)}")
                                }
                            }
                        ) {
                            showQueueDialog = false
                            if (index != currentIndex) goTo(index)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showMoreDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(video.title.ifBlank { strings.untitledVideo }, maxLines = 2) },
            text = {
                Column {
                    SurfaceOptionRow(
                        IconKind.CC,
                        t(language, "Subtitle eksternal .srt…", "External .srt subtitle…")
                    ) {
                        showMoreDialog = false
                        subtitlePicker.launch(arrayOf("*/*"))
                    }
                    SurfaceOptionRow(
                        IconKind.HEART,
                        if (controller.prefs.isFavoriteVideo(video.key))
                            t(language, "Hapus dari favorit video", "Remove from video favorites")
                        else t(language, "Tambah ke favorit video", "Add to video favorites")
                    ) {
                        controller.prefs.toggleFavoriteVideo(video)
                        controller.bump()
                        showMoreDialog = false
                    }
                    SurfaceOptionRow(
                        IconKind.BOOKMARK,
                        if (controller.prefs.isInWatchlist(video.key))
                            t(language, "Hapus dari tonton nanti", "Remove from watch later")
                        else t(language, "Simpan ke tonton nanti", "Save to watch later")
                    ) {
                        controller.prefs.toggleWatchlist(video)
                        controller.bump()
                        showMoreDialog = false
                    }
                    SurfaceOptionRow(
                        IconKind.DOWNLOAD,
                        t(language, "Unduh untuk offline", "Download for offline")
                    ) {
                        TdManager.startDownload(video)
                        controller.showToast(
                            t(language, "Unduhan dimulai.", "Download started.")
                        )
                        showMoreDialog = false
                    }
                    SurfaceOptionRow(
                        IconKind.SAVED,
                        t(language, "Simpan ke Pesan Tersimpan", "Save to Saved Messages")
                    ) {
                        scope.launch {
                            val ok = TdManager.forwardToSaved(video)
                            controller.showToast(
                                if (ok) t(language, "Tersimpan di Pesan Tersimpan.", "Saved to Saved Messages.")
                                else t(language, "Gagal menyimpan.", "Couldn't save.")
                            )
                        }
                        showMoreDialog = false
                    }
                    SurfaceOptionRow(
                        IconKind.EXTERNAL,
                        t(language, "Buka dengan pemutar eksternal", "Open with external player")
                    ) {
                        scope.launch { openExternalPlayer(controller, context, video) }
                        showMoreDialog = false
                    }
                    SurfaceOptionRow(
                        IconKind.CHECK,
                        if (controller.autoplayNext)
                            t(language, "Autoplay berikutnya: aktif", "Autoplay next: on")
                        else t(language, "Autoplay berikutnya: mati", "Autoplay next: off")
                    ) {
                        controller.autoplayNext = !controller.autoplayNext
                        controller.prefs.autoplayNext = controller.autoplayNext
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun SeekButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        TextButton(onClick = onClick) {
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

fun trimSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString()
    else speed.toString().trimEnd('0').trimEnd('.')

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val override: TrackSelectionOverride?
)

fun collectTracks(player: Player, trackType: Int): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    val groups = player.currentTracks.groups
    groups.forEachIndexed { groupIndex, group ->
        if (group.type != trackType) return@forEachIndexed
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val format = group.getTrackFormat(i)
            val label = buildList {
                format.label?.takeIf { it.isNotBlank() }?.let { add(it) }
                format.language?.takeIf { it.isNotBlank() && it != "und" }?.let { add(it) }
                format.codecs?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (format.channelCount > 0) add("${format.channelCount}ch")
            }.joinToString(" • ").ifBlank { "Track ${result.size + 1}" }
            result.add(
                TrackOption(
                    groupIndex = groupIndex,
                    trackIndex = i,
                    label = label,
                    language = format.language ?: "",
                    isSelected = group.isTrackSelected(i),
                    override = TrackSelectionOverride(group.mediaTrackGroup, i)
                )
            )
        }
    }
    return result
}

fun applyTrackSelection(player: Player, trackType: Int, track: TrackOption?) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (track == null) {
        builder.setTrackTypeDisabled(trackType, true)
    } else {
        builder.setTrackTypeDisabled(trackType, false)
        track.override?.let { builder.setOverrideForType(it) }
    }
    player.trackSelectionParameters = builder.build()
}

/** Terapkan trek tersimpan per video bila bahasa trek cocok. */
fun applySavedTracks(controller: AppController, player: Player, video: VideoItem) {
    val prefs = controller.prefs.playerPrefs(video.key)
    if (prefs.audioLanguage.isNotBlank()) {
        collectTracks(player, C.TRACK_TYPE_AUDIO)
            .firstOrNull { it.language == prefs.audioLanguage && !it.isSelected }
            ?.let { applyTrackSelection(player, C.TRACK_TYPE_AUDIO, it) }
    }
    if (prefs.subtitlesOff) {
        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        player.trackSelectionParameters = builder.build()
    } else if (prefs.subtitleLanguage.isNotBlank()) {
        collectTracks(player, C.TRACK_TYPE_TEXT)
            .firstOrNull { it.language == prefs.subtitleLanguage && !it.isSelected }
            ?.let { applyTrackSelection(player, C.TRACK_TYPE_TEXT, it) }
    }
}

@Composable
fun TrackDialog(
    controller: AppController,
    title: String,
    tracks: List<TrackOption>,
    onDismiss: () -> Unit,
    onSelect: (TrackOption?) -> Unit,
    allowOff: Boolean,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    val strings = LocalStrings.current
    val language = controller.language
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(title) },
        text = {
            Column {
                if (tracks.isEmpty()) {
                    Text(
                        t(
                            language,
                            "Tidak ada trek yang tersedia pada video ini.",
                            "No tracks available in this video."
                        )
                    )
                }
                if (allowOff) {
                    SurfaceOptionRow(IconKind.CLOSE, strings.noSubtitle) { onSelect(null) }
                }
                tracks.forEach { track ->
                    SurfaceOptionRow(
                        icon = if (track.isSelected) IconKind.CHECK else IconKind.AUDIO,
                        label = track.label
                    ) { onSelect(track) }
                }
                if (extraActionLabel != null && onExtraAction != null) {
                    SurfaceOptionRow(IconKind.PLUS, extraActionLabel) { onExtraAction() }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}

private fun copySubtitleToCache(context: Context, uri: Uri, videoKey: String): String? {
    return runCatching {
        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        val safeName = videoKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val target = File(dir, "$safeName.srt")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        if (target.length() == 0L) null else target.absolutePath
    }.getOrNull()
}

private fun currentBrightness(activity: Activity?): Float {
    val value = activity?.window?.attributes?.screenBrightness ?: -1f
    return if (value < 0f) 0.7f else value
}

private fun adjustBrightness(activity: Activity?, steps: Int) {
    val window = activity?.window ?: return
    val current = currentBrightness(activity)
    val next = (current + steps * 0.06f).coerceIn(0.03f, 1f)
    val params = window.attributes
    params.screenBrightness = next
    window.attributes = params
}

private fun currentVolumePercent(context: Context): Int {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    return (current * 100) / max
}

private fun adjustVolume(context: Context, steps: Int) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val next = (current + steps).coerceIn(0, max)
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
}
