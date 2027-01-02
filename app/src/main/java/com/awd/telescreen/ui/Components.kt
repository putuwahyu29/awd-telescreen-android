package com.awd.telescreen.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.awd.telescreen.td.TdManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailCache {
    private val cache = object : LruCache<Int, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    }
    fun get(fileId: Int): Bitmap? = cache.get(fileId)
    fun put(fileId: Int, bitmap: Bitmap) {
        cache.put(fileId, bitmap)
    }
}

fun decodeMiniThumbnail(data: ByteArray?): Bitmap? {
    if (data == null || data.isEmpty()) return null
    return runCatching { BitmapFactory.decodeByteArray(data, 0, data.size) }.getOrNull()
}

fun decodeBitmapFile(path: String, maxDimension: Int = 960): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= maxDimension || h / 2 >= maxDimension) {
            w /= 2; h /= 2; sample *= 2
        }
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

/**
 * Gambar thumbnail: minithumbnail tampil seketika, lalu thumbnail file
 * diunduh dari Telegram dan menggantikannya.
 */
@Composable
fun RemoteThumbnail(
    fileId: Int?,
    miniThumbnail: ByteArray?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: IconKind = IconKind.VIDEO
) {
    var bitmap by remember(fileId) {
        mutableStateOf(
            fileId?.let { ThumbnailCache.get(it) } ?: decodeMiniThumbnail(miniThumbnail)
        )
    }
    LaunchedEffect(fileId) {
        if (fileId == null) return@LaunchedEffect
        if (ThumbnailCache.get(fileId) != null) {
            bitmap = ThumbnailCache.get(fileId)
            return@LaunchedEffect
        }
        val path = TdManager.downloadFileFully(fileId, priority = 4, timeoutMs = 25_000)
        if (path != null) {
            val decoded = withContext(Dispatchers.IO) { decodeBitmapFile(path, 720) }
            if (decoded != null) {
                ThumbnailCache.put(fileId, decoded)
                bitmap = decoded
            }
        }
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        } else {
            AppIcon(
                kind = placeholderIcon,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                size = if (LocalIsTv.current) 40.dp else 28.dp
            )
        }
    }
}

@Composable
fun AvatarImage(
    fileId: Int?,
    miniThumbnail: ByteArray?,
    title: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(fileId) {
        mutableStateOf(fileId?.let { ThumbnailCache.get(it) } ?: decodeMiniThumbnail(miniThumbnail))
    }
    LaunchedEffect(fileId) {
        if (fileId == null || ThumbnailCache.get(fileId) != null) {
            if (fileId != null) bitmap = ThumbnailCache.get(fileId) ?: bitmap
            return@LaunchedEffect
        }
        val path = TdManager.downloadFileFully(fileId, priority = 4, timeoutMs = 20_000)
        if (path != null) {
            val decoded = withContext(Dispatchers.IO) { decodeBitmapFile(path, 360) }
            if (decoded != null) {
                ThumbnailCache.put(fileId, decoded)
                bitmap = decoded
            }
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = title.trim().take(1).uppercase().ifBlank { "?" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Kartu yang bisa difokus D-pad (TV) dan disentuh (HP).
 * Fokus ditandai bingkai terang + sedikit membesar, sangat jelas dari jauh.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, label = "cardScale")
    val shape = RoundedCornerShape(if (LocalIsTv.current) 16.dp else 12.dp)
    Surface(
        modifier = modifier
            .scale(scale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.onBackground
                else Color.Transparent,
                shape = shape
            )
            .clip(shape)
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
        shape = shape,
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: IconKind? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .height(if (LocalIsTv.current) 56.dp else 44.dp)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                shape = RoundedCornerShape(50)
            ),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = PaddingValues(horizontal = 22.dp)
    ) {
        if (icon != null) {
            AppIcon(icon, MaterialTheme.colorScheme.onPrimary, size = if (LocalIsTv.current) 22.dp else 18.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: IconKind? = null,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .height(if (LocalIsTv.current) 56.dp else 44.dp)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(50)
            ),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (icon != null) {
            AppIcon(icon, MaterialTheme.colorScheme.onSurface, size = if (LocalIsTv.current) 22.dp else 18.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: IconKind? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val container = if (selected) MaterialTheme.colorScheme.onBackground
    else MaterialTheme.colorScheme.surfaceVariant
    val content = if (selected) MaterialTheme.colorScheme.background
    else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.primary
                else Color.Transparent,
                shape = RoundedCornerShape(50)
            )
            .clip(RoundedCornerShape(50))
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (LocalIsTv.current) 18.dp else 12.dp, vertical = if (LocalIsTv.current) 11.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                AppIcon(icon, content, size = if (LocalIsTv.current) 20.dp else 16.dp)
                Spacer(Modifier.width(7.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun Badge(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(7.dp),
        color = container,
        contentColor = content
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, icon: IconKind? = null) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            AppIcon(icon, MaterialTheme.colorScheme.onBackground, size = if (LocalIsTv.current) 26.dp else 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyState(title: String, hint: String, modifier: Modifier = Modifier, icon: IconKind = IconKind.VIDEO) {
    Column(
        modifier = modifier.fillMaxWidth().padding(if (LocalIsTv.current) 32.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(icon, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), size = if (LocalIsTv.current) 56.dp else 40.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun LoadingState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(if (LocalIsTv.current) 40.dp else 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun IconActionButton(
    icon: IconKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(size)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape
            )
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = interaction, indication = null) { onClick() }
            .focusable(interactionSource = interaction),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(icon, tint, size = iconSize)
        @Suppress("UNUSED_EXPRESSION")
        contentDescription
    }
}
