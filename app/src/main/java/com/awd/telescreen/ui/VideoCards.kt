package com.awd.telescreen.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.awd.telescreen.data.VideoItem
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VideoCard(
    controller: AppController,
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showChatTitle: Boolean = false
) {
    val strings = LocalStrings.current
    val language = controller.language
    // refreshTick dibaca agar badge favorit/watched ikut segar.
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick
    val progress = controller.prefs.progressFor(video.chatId, video.messageId)
    val watched = controller.prefs.isWatched(video.key)
    var showOptions by remember { mutableStateOf(false) }

    FocusableCard(
        onClick = onClick,
        onLongClick = { showOptions = true },
        modifier = modifier
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(if (controller.isTv) 16.dp else 12.dp))
            ) {
                RemoteThumbnail(
                    fileId = video.thumbnailFileId,
                    miniThumbnail = video.miniThumbnail,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize()
                )
                if (video.durationSeconds > 0) {
                    Badge(
                        Format.duration(video.durationSeconds),
                        Color.Black.copy(alpha = 0.8f), Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    )
                }
                if (progress != null && progress.fraction > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = Color(0xFFFF0033),
                        trackColor = Color.White.copy(alpha = 0.35f)
                    )
                }
            }
            // Baris ala YouTube: avatar channel + judul 2 baris + metadata.
            Row(
                modifier = Modifier.padding(
                    start = if (controller.isTv) 4.dp else 0.dp,
                    end = 0.dp,
                    top = if (controller.isTv) 14.dp else 10.dp,
                    bottom = if (controller.isTv) 6.dp else 4.dp
                ),
                verticalAlignment = Alignment.Top
            ) {
                AvatarImage(
                    fileId = null,
                    miniThumbnail = null,
                    title = video.chatTitle.ifBlank { video.title },
                    size = if (controller.isTv) 44.dp else 36.dp
                )
                Spacer(Modifier.width(if (controller.isTv) 14.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title.ifBlank { strings.untitledVideo },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    val meta = buildList {
                        if (showChatTitle && video.chatTitle.isNotBlank()) add(video.chatTitle)
                        if (video.sizeBytes > 0) add(Format.fileSize(video.sizeBytes))
                        if (video.dateEpochSeconds > 0) {
                            add(Format.date(video.dateEpochSeconds, language))
                        }
                        if (watched) add(t(language, "Sudah ditonton", "Watched"))
                    }.joinToString("  •  ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconActionButton(
                    icon = IconKind.MORE,
                    contentDescription = t(language, "Opsi video", "Video options"),
                    onClick = { showOptions = true },
                    size = if (controller.isTv) 44.dp else 36.dp,
                    iconSize = if (controller.isTv) 20.dp else 18.dp,
                    container = Color.Transparent
                )
            }
        }
    }

    if (showOptions) {
        VideoOptionsDialog(
            controller = controller,
            video = video,
            onDismiss = { showOptions = false },
            onPlay = {
                showOptions = false
                onClick()
            }
        )
    }
}

@Composable
fun VideoOptionsDialog(
    controller: AppController,
    video: VideoItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick
    val isFavorite = controller.prefs.isFavoriteVideo(video.key)
    val inWatchlist = controller.prefs.isInWatchlist(video.key)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                video.title.ifBlank { strings.untitledVideo },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column {
                val meta = buildList {
                    if (video.chatTitle.isNotBlank()) add(video.chatTitle)
                    if (video.durationSeconds > 0) add(Format.duration(video.durationSeconds))
                    if (video.sizeBytes > 0) add(Format.fileSize(video.sizeBytes))
                    val res = Format.resolution(video.width, video.height)
                    if (res.isNotEmpty()) add(res)
                    if (video.fileName.isNotBlank()) add(video.fileName)
                }.joinToString("  •  ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(14.dp))
                }
                OptionRow(IconKind.PLAY, strings.play) { onPlay() }
                OptionRow(
                    IconKind.HEART,
                    if (isFavorite) t(language, "Hapus dari favorit video", "Remove from video favorites")
                    else t(language, "Tambah ke favorit video", "Add to video favorites")
                ) {
                    controller.prefs.toggleFavoriteVideo(video)
                    controller.bump()
                    onDismiss()
                }
                OptionRow(
                    IconKind.BOOKMARK,
                    if (inWatchlist) t(language, "Hapus dari tonton nanti", "Remove from watch later")
                    else t(language, "Simpan ke tonton nanti", "Save to watch later")
                ) {
                    controller.prefs.toggleWatchlist(video)
                    controller.bump()
                    onDismiss()
                }
                OptionRow(
                    IconKind.DOWNLOAD,
                    t(language, "Unduh untuk offline", "Download for offline")
                ) {
                    TdManager.startDownload(video)
                    controller.showToast(
                        t(language, "Unduhan dimulai. Lihat tab Unduhan.", "Download started. See the Downloads tab.")
                    )
                    onDismiss()
                }
                OptionRow(
                    IconKind.SAVED,
                    t(language, "Simpan ke Pesan Tersimpan", "Save to Saved Messages")
                ) {
                    scope.launch {
                        val ok = TdManager.forwardToSaved(video)
                        controller.showToast(
                            if (ok) t(language, "Tersimpan di Pesan Tersimpan.", "Saved to Saved Messages.")
                            else t(language, "Gagal menyimpan (mungkin chat terproteksi).", "Couldn't save (the chat may be protected).")
                        )
                    }
                    onDismiss()
                }
                OptionRow(
                    IconKind.LINK,
                    t(language, "Salin tautan pesan", "Copy message link")
                ) {
                    scope.launch {
                        val link = TdManager.messageLink(video)
                        if (link != null) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Telegram", link))
                            controller.showToast(t(language, "Tautan disalin.", "Link copied."))
                        } else {
                            controller.showToast(
                                t(language, "Tautan tidak tersedia untuk pesan ini.", "No link available for this message.")
                            )
                        }
                    }
                    onDismiss()
                }
                OptionRow(
                    IconKind.EXTERNAL,
                    t(language, "Buka dengan pemutar eksternal", "Open with external player")
                ) {
                    scope.launch { openExternalPlayer(controller, context, video) }
                    onDismiss()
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

@Composable
private fun OptionRow(icon: IconKind, label: String, onClick: () -> Unit) {
    SurfaceOptionRow(icon, label, onClick)
}

@Composable
fun SurfaceOptionRow(icon: IconKind, label: String, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    androidx.compose.material3.Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
            )
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (LocalIsTv.current) 13.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(icon, MaterialTheme.colorScheme.onSurface, size = if (LocalIsTv.current) 23.dp else 20.dp)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}


suspend fun openExternalPlayer(controller: AppController, context: Context, video: VideoItem) {
    val language = controller.language
    val file = TdManager.getFile(video.fileId)
    val local = file?.local
    if (local == null || !local.isDownloadingCompleted || local.path.isNullOrEmpty()) {
        TdManager.startDownload(video)
        controller.showToast(
            t(
                language,
                "Video belum terunduh penuh. Unduhan dimulai; buka lagi setelah selesai di tab Unduhan.",
                "Video isn't fully downloaded yet. Download started; try again from the Downloads tab when done."
            )
        )
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", File(local.path)
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, video.mimeType.ifBlank { "video/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, video.title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }.onFailure {
        Toast.makeText(
            context,
            t(language, "Tidak ada pemutar eksternal yang bisa membuka video ini.", "No external player can open this video."),
            Toast.LENGTH_LONG
        ).show()
    }
}
