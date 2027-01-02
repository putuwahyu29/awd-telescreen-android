package com.awd.telescreen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.awd.telescreen.td.TdManager

private data class TabDef(val tab: MainTab, val icon: IconKind, val labelId: String, val labelEn: String)

private val TABS = listOf(
    TabDef(MainTab.HOME, IconKind.HOME, "Beranda", "Home"),
    TabDef(MainTab.LIBRARY, IconKind.LIST, "Pustaka", "Library"),
    TabDef(MainTab.SEARCH, IconKind.SEARCH, "Cari", "Search"),
    TabDef(MainTab.DOWNLOADS, IconKind.DOWNLOAD, "Unduhan", "Downloads"),
    TabDef(MainTab.SETTINGS, IconKind.SETTINGS, "Pengaturan", "Settings")
)

@Composable
fun TvRail(controller: AppController, currentTab: MainTab, onSelect: (MainTab) -> Unit) {
    val account by TdManager.account.collectAsState()
    val downloads by TdManager.downloads.collectAsState()
    val activeDownloads = downloads.count {
        it.status == com.awd.telescreen.data.DownloadStatus.DOWNLOADING
    }
    Column(
        modifier = Modifier
            .width(TvRailWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 36.dp, end = 18.dp, top = 32.dp, bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(9.dp)
            ) {
                AppIcon(IconKind.PLAY, MaterialTheme.colorScheme.onPrimary, size = 26.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "TeleScreen",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    t(controller.language, "Video Telegram", "Telegram videos"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(34.dp))
        TABS.forEach { def ->
            RailItem(
                icon = def.icon,
                label = t(controller.language, def.labelId, def.labelEn),
                selected = currentTab == def.tab,
                badge = if (def.tab == MainTab.DOWNLOADS && activeDownloads > 0)
                    activeDownloads.toString() else null,
                onClick = { onSelect(def.tab) }
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.weight(1f))
        account?.let { acc ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarImage(null, null, acc.displayName, size = 42.dp)
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        acc.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (acc.username.isNotBlank()) {
                        Text(
                            "@${acc.username}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RailItem(
    icon: IconKind,
    label: String,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val container = when {
        focused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    val content = when {
        focused -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(icon, content, size = 26.dp)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (badge != null) {
                Badge(badge, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
            }
        }
    }
}

@Composable
fun PhoneBottomBar(
    controller: AppController,
    currentTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(56.dp)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TABS.forEach { def ->
                val selected = currentTab == def.tab
                val tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(def.tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppIcon(def.icon, tint, size = 22.dp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        t(controller.language, def.labelId, def.labelEn),
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Rail ringkas (ikon + label kecil) untuk HP landscape dan tablet. */
@Composable
fun CompactRail(controller: AppController, currentTab: MainTab, onSelect: (MainTab) -> Unit) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(9.dp)
        ) {
            AppIcon(IconKind.PLAY, MaterialTheme.colorScheme.onPrimary, size = 24.dp)
        }
        Spacer(Modifier.height(14.dp))
        TABS.forEach { def ->
            val selected = currentTab == def.tab
            val tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.surfaceVariant
                        else Color.Transparent
                    )
                    .clickable { onSelect(def.tab) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIcon(def.icon, tint, size = 22.dp)
                Spacer(Modifier.height(3.dp))
                Text(
                    t(controller.language, def.labelId, def.labelEn),
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    maxLines = 1
                )
            }
        }
    }
}
