package com.awd.telescreen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.awd.telescreen.BuildConfig
import com.awd.telescreen.data.ProxyInfo
import com.awd.telescreen.data.SessionInfo
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.util.Format
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    controller: AppController,
    onEditCredentials: () -> Unit,
    onOpenHidden: () -> Unit
) {
    val strings = LocalStrings.current
    val language = controller.language
    val account by TdManager.account.collectAsState()
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableLongStateOf(-1) }
    var showClearCache by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION")
    controller.refreshTick

    LaunchedEffect(Unit) {
        cacheBytes = TdManager.storageSizeBytes()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (controller.isTv) 48.dp else 16.dp,
            vertical = if (controller.isTv) 28.dp else 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Text(
                strings.settings,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Akun + statistik
        item {
            SettingsCard {
                SectionTitle(strings.account, icon = IconKind.USER)
                Spacer(Modifier.height(16.dp))
                account?.let { acc ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarImage(null, null, acc.displayName, size = 58.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                acc.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                buildList {
                                    if (acc.username.isNotBlank()) add("@${acc.username}")
                                    if (acc.phoneNumber.isNotBlank()) add("+${acc.phoneNumber}")
                                }.joinToString("  •  "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } ?: Text(
                    strings.waitingTelegram,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    StatBlock(
                        value = controller.prefs.statVideosWatched.toString(),
                        label = t(language, "Video selesai ditonton", "Videos finished")
                    )
                    StatBlock(
                        value = formatWatchTime(controller.prefs.statWatchedMs, language),
                        label = t(language, "Total waktu menonton", "Total watch time")
                    )
                    StatBlock(
                        value = controller.prefs.history().size.toString(),
                        label = t(language, "Di riwayat", "In history")
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton(
                        text = t(language, "Sesi aktif", "Active sessions"),
                        icon = IconKind.PHONE,
                        onClick = { showSessionsDialog = true }
                    )
                    SecondaryButton(
                        text = strings.logout,
                        icon = IconKind.LOGOUT,
                        onClick = { showLogout = true }
                    )
                }
            }
        }

        // Bahasa & tampilan
        item {
            SettingsCard {
                SectionTitle(
                    t(language, "Bahasa & tampilan", "Language & appearance"),
                    icon = IconKind.GLOBE
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    strings.language,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        strings.indonesian, controller.language == "id",
                        {
                            controller.language = "id"
                            controller.prefs.language = "id"
                        }
                    )
                    FilterChip(
                        strings.english, controller.language == "en",
                        {
                            controller.language = "en"
                            controller.prefs.language = "en"
                        }
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    t(language, "Tema (HP)", "Theme (phone)"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (controller.isTv) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t(
                            language,
                            "Di TV tema selalu gelap sinematik agar nyaman ditonton dari jauh.",
                            "On TV the theme is always cinematic dark for comfortable viewing."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        t(language, "Gelap", "Dark"), controller.themeMode == "dark",
                        {
                            controller.themeMode = "dark"
                            controller.prefs.themeMode = "dark"
                        },
                        icon = IconKind.MOON
                    )
                    FilterChip(
                        t(language, "Terang", "Light"), controller.themeMode == "light",
                        {
                            controller.themeMode = "light"
                            controller.prefs.themeMode = "light"
                        },
                        icon = IconKind.SUN
                    )
                    FilterChip(
                        t(language, "Sistem", "System"), controller.themeMode == "system",
                        {
                            controller.themeMode = "system"
                            controller.prefs.themeMode = "system"
                        },
                        icon = IconKind.PHONE
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    t(language, "Ukuran poster", "Poster size"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        132 to t(language, "Kecil", "Small"),
                        168 to t(language, "Sedang", "Medium"),
                        220 to t(language, "Besar", "Large")
                    ).forEach { (dp, label) ->
                        FilterChip(
                            label, controller.gridCardDp == dp,
                            {
                                controller.gridCardDp = dp
                                controller.prefs.gridCardDp = dp
                            }
                        )
                    }
                }
            }
        }

        // Pemutaran
        item {
            SettingsCard {
                SectionTitle(t(language, "Pemutaran", "Playback"), icon = IconKind.PLAY)
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = t(language, "Autoplay video berikutnya", "Autoplay next video"),
                    subtitle = t(
                        language,
                        "Lanjut otomatis ke video berikutnya dalam antrean.",
                        "Automatically continue to the next video in the queue."
                    ),
                    checked = controller.autoplayNext,
                    onCheckedChange = {
                        controller.autoplayNext = it
                        controller.prefs.autoplayNext = it
                    }
                )
                ToggleRow(
                    title = t(language, "Mode hemat data", "Data saver mode"),
                    subtitle = t(
                        language,
                        "Memakai kualitas alternatif lebih rendah dari Telegram bila tersedia.",
                        "Uses lower alternative quality from Telegram when available."
                    ),
                    checked = controller.dataSaver,
                    onCheckedChange = {
                        controller.dataSaver = it
                        controller.prefs.dataSaver = it
                    }
                )
            }
        }

        // Cache & unduhan
        item {
            SettingsCard {
                SectionTitle(strings.cache, icon = IconKind.STORAGE)
                Spacer(Modifier.height(14.dp))
                Text(
                    "${strings.cacheSize}: " +
                        if (cacheBytes < 0) "…" else Format.fileSize(cacheBytes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    t(language, "Batas cache otomatis", "Automatic cache limit"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        512 to "512 MB",
                        1024 to "1 GB",
                        2048 to "2 GB",
                        5120 to "5 GB",
                        0 to t(language, "Tanpa batas", "Unlimited")
                    ).forEach { (mb, label) ->
                        item {
                            FilterChip(
                                label, controller.cacheLimitMb == mb,
                                {
                                    controller.cacheLimitMb = mb
                                    controller.prefs.cacheLimitMb = mb
                                    TdManager.enforceCacheLimit()
                                    scope.launch {
                                        kotlinx.coroutines.delay(800)
                                        cacheBytes = TdManager.storageSizeBytes()
                                    }
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    t(
                        language,
                        "Bila cache melewati batas, file terlama dibersihkan otomatis saat aplikasi dibuka.",
                        "When the cache exceeds the limit, oldest files are cleaned automatically on app start."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                SecondaryButton(
                    text = strings.clearCache,
                    icon = IconKind.TRASH,
                    enabled = !busy,
                    onClick = { showClearCache = true }
                )
                Spacer(Modifier.height(12.dp))
                SecondaryButton(
                    text = t(language, "Hapus riwayat & lanjut menonton", "Clear history & continue watching"),
                    icon = IconKind.HISTORY,
                    enabled = !busy,
                    onClick = {
                        controller.prefs.clearHistory()
                        controller.prefs.clearProgress()
                        controller.bump()
                        controller.showToast(
                            t(language, "Riwayat dihapus.", "History cleared.")
                        )
                    }
                )
            }
        }

        // Privasi
        item {
            SettingsCard {
                SectionTitle(t(language, "Privasi", "Privacy"), icon = IconKind.SHIELD)
                Spacer(Modifier.height(8.dp))
                SurfaceOptionRow(
                    IconKind.LOCK,
                    if (controller.prefs.hasPin)
                        t(language, "PIN aplikasi: aktif — ubah / hapus", "App PIN: on — change / remove")
                    else t(language, "Atur PIN aplikasi", "Set app PIN")
                ) { showPinDialog = true }
                SurfaceOptionRow(
                    IconKind.EYE_OFF,
                    t(language, "Chat tersembunyi", "Hidden chats")
                ) { onOpenHidden() }
                Text(
                    t(
                        language,
                        "PIN melindungi daftar chat tersembunyi di perangkat ini. PIN disimpan sebagai hash, bukan teks asli.",
                        "The PIN protects the hidden-chat list on this device. It is stored hashed, not as plain text."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Koneksi
        item {
            SettingsCard {
                SectionTitle(t(language, "Koneksi", "Connection"), icon = IconKind.PROXY)
                Spacer(Modifier.height(8.dp))
                SurfaceOptionRow(
                    IconKind.PROXY,
                    t(language, "Proxy MTProto / SOCKS5", "MTProto / SOCKS5 proxy")
                ) { showProxyDialog = true }
                SurfaceOptionRow(
                    IconKind.SETTINGS,
                    strings.apiCredentials
                ) { onEditCredentials() }
                Text(
                    t(
                        language,
                        "api_id saat ini: ${controller.prefs.apiId}. Kredensial hanya tersimpan di perangkat ini.",
                        "Current api_id: ${controller.prefs.apiId}. Credentials live only on this device."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Tentang
        item {
            SettingsCard {
                SectionTitle(t(language, "Tentang", "About"), icon = IconKind.INFO)
                Spacer(Modifier.height(12.dp))
                Text(
                    "${strings.appName} • ${strings.version} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    strings.aboutBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    strings.notAffiliated,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showClearCache) {
        AlertDialog(
            onDismissRequest = { showClearCache = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(strings.clearCacheConfirmTitle) },
            text = { Text(strings.clearCacheConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    showClearCache = false
                    busy = true
                    scope.launch {
                        cacheBytes = TdManager.optimizeStorage(0)
                        busy = false
                        controller.showToast(strings.cacheCleared)
                    }
                }) {
                    Text(strings.yes, color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCache = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(strings.logoutConfirmTitle) },
            text = { Text(strings.logoutConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    controller.pinUnlocked = false
                    scope.launch { TdManager.logOut() }
                }) {
                    Text(strings.logout, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showProxyDialog) {
        ProxyDialog(controller = controller, onDismiss = { showProxyDialog = false })
    }
    if (showSessionsDialog) {
        SessionsDialog(controller = controller, onDismiss = { showSessionsDialog = false })
    }
    if (showPinDialog) {
        PinDialog(
            controller = controller,
            onDismiss = { showPinDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(22.dp)) { content() }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatWatchTime(ms: Long, language: String): String {
    val totalMinutes = ms / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> t(language, "${hours}j ${minutes}m", "${hours}h ${minutes}m")
        minutes > 0 -> t(language, "${minutes} menit", "${minutes} min")
        else -> "0"
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}

@Composable
private fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
private fun ProxyDialog(controller: AppController, onDismiss: () -> Unit) {
    val language = controller.language
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var proxies by remember { mutableStateOf<List<ProxyInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var type by remember { mutableStateOf("mtproto") }
    var server by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun reload() {
        loading = true
        scope.launch {
            proxies = TdManager.listProxies()
            loading = false
        }
    }
    LaunchedEffect(Unit) { reload() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(t(language, "Proxy Telegram", "Telegram proxy")) },
        text = {
            LazyColumn(modifier = Modifier.height(520.dp)) {
                item {
                    Text(
                        t(
                            language,
                            "Proxy membantu bila Telegram diblokir jaringan. Hanya gunakan proxy yang Anda percaya.",
                            "A proxy helps if Telegram is blocked on your network. Only use proxies you trust."
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    if (loading) {
                        Text(strings.waitingTelegram)
                    } else if (proxies.isEmpty()) {
                        Text(t(language, "Belum ada proxy tersimpan.", "No saved proxies yet."))
                    }
                }
                items(proxies.size) { index ->
                    val proxy = proxies[index]
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            "${proxy.typeLabel} • ${proxy.server}:${proxy.port}" +
                                if (proxy.isEnabled) "  •  " +
                                    t(language, "aktif", "active") else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!proxy.isEnabled) {
                                SecondaryButton(
                                    text = t(language, "Aktifkan", "Enable"),
                                    icon = IconKind.CHECK,
                                    onClick = {
                                        scope.launch {
                                            TdManager.enableProxy(proxy.id)
                                            reload()
                                        }
                                    }
                                )
                            } else {
                                SecondaryButton(
                                    text = t(language, "Nonaktifkan", "Disable"),
                                    icon = IconKind.CLOSE,
                                    onClick = {
                                        scope.launch {
                                            TdManager.disableProxy()
                                            reload()
                                        }
                                    }
                                )
                            }
                            SecondaryButton(
                                text = t(language, "Hapus", "Remove"),
                                icon = IconKind.TRASH,
                                onClick = {
                                    scope.launch {
                                        TdManager.removeProxy(proxy.id)
                                        reload()
                                    }
                                }
                            )
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        t(language, "Tambah proxy", "Add proxy"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip("MTProto", type == "mtproto", { type = "mtproto" })
                        FilterChip("SOCKS5", type == "socks5", { type = "socks5" })
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingsTextField(server, { server = it }, "Server")
                    Spacer(Modifier.height(10.dp))
                    SettingsTextField(
                        port, { port = it.filter { c -> c.isDigit() } }, "Port",
                        keyboardType = KeyboardType.Number
                    )
                    Spacer(Modifier.height(10.dp))
                    if (type == "mtproto") {
                        SettingsTextField(secret, { secret = it }, "Secret")
                    } else {
                        SettingsTextField(
                            username, { username = it },
                            t(language, "Nama pengguna (opsional)", "Username (optional)")
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingsTextField(
                            password, { password = it },
                            t(language, "Kata sandi (opsional)", "Password (optional)"),
                            isPassword = true
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(
                        text = t(language, "Tambah & aktifkan", "Add & enable"),
                        icon = IconKind.PLUS,
                        enabled = !busy && server.isNotBlank() &&
                            (port.toIntOrNull() ?: 0) in 1..65535 &&
                            (type != "mtproto" || secret.isNotBlank()),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            busy = true
                            scope.launch {
                                val ok = if (type == "mtproto") {
                                    TdManager.addMtprotoProxy(
                                        server, port.toInt(), secret
                                    )
                                } else {
                                    TdManager.addSocks5Proxy(
                                        server, port.toInt(), username, password
                                    )
                                }
                                busy = false
                                if (ok) {
                                    controller.showToast(
                                        t(language, "Proxy ditambahkan dan diaktifkan.", "Proxy added and enabled.")
                                    )
                                    server = ""; port = ""; secret = ""
                                    username = ""; password = ""
                                    reload()
                                } else {
                                    controller.showToast(
                                        t(language, "Proxy ditolak. Periksa server/port/secret.", "Proxy rejected. Check server/port/secret.")
                                    )
                                }
                            }
                        }
                    )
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
private fun SessionsDialog(controller: AppController, onDismiss: () -> Unit) {
    val language = controller.language
    val strings = LocalStrings.current
    var sessions by remember { mutableStateOf<List<SessionInfo>?>(null) }
    LaunchedEffect(Unit) {
        sessions = TdManager.activeSessions()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(t(language, "Sesi aktif Telegram", "Active Telegram sessions")) },
        text = {
            val list = sessions
            when {
                list == null -> Text(strings.waitingTelegram)
                list.isEmpty() -> Text(
                    t(language, "Tidak ada data sesi.", "No session data.")
                )
                else -> LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(list.size) { index ->
                        val session = list[index]
                        Column(modifier = Modifier.padding(vertical = 9.dp)) {
                            Text(
                                buildString {
                                    append(session.appName.ifBlank { "Telegram" })
                                    if (session.isCurrent) {
                                        append("  •  ")
                                        append(t(language, "perangkat ini", "this device"))
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                buildList {
                                    if (session.deviceModel.isNotBlank()) add(session.deviceModel)
                                    if (session.platform.isNotBlank()) add(session.platform)
                                    if (session.location.isNotBlank()) add(session.location)
                                    if (session.lastActiveDate > 0) {
                                        add(Format.date(session.lastActiveDate, language))
                                    }
                                }.joinToString("  •  "),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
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
private fun PinDialog(controller: AppController, onDismiss: () -> Unit) {
    val language = controller.language
    val strings = LocalStrings.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val hasPin = controller.prefs.hasPin

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                if (hasPin) t(language, "Ubah PIN aplikasi", "Change app PIN")
                else t(language, "Atur PIN aplikasi", "Set app PIN")
            )
        },
        text = {
            Column {
                Text(
                    t(
                        language,
                        "PIN 4–8 digit melindungi daftar chat tersembunyi.",
                        "A 4–8 digit PIN protects the hidden-chat list."
                    )
                )
                Spacer(Modifier.height(16.dp))
                SettingsTextField(
                    pin, { pin = it.filter { c -> c.isDigit() }.take(8) },
                    t(language, "PIN baru", "New PIN"),
                    keyboardType = KeyboardType.NumberPassword,
                    isPassword = true
                )
                Spacer(Modifier.height(10.dp))
                SettingsTextField(
                    confirmPin, { confirmPin = it.filter { c -> c.isDigit() }.take(8) },
                    t(language, "Ulangi PIN", "Repeat PIN"),
                    keyboardType = KeyboardType.NumberPassword,
                    isPassword = true
                )
                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
                if (hasPin) {
                    Spacer(Modifier.height(16.dp))
                    SecondaryButton(
                        text = t(language, "Hapus PIN", "Remove PIN"),
                        icon = IconKind.TRASH,
                        onClick = {
                            controller.prefs.setPin(null)
                            controller.pinUnlocked = false
                            controller.bump()
                            controller.showToast(t(language, "PIN dihapus.", "PIN removed."))
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pin.length < 4 -> error =
                        t(language, "PIN minimal 4 digit.", "PIN must be at least 4 digits.")
                    pin != confirmPin -> error =
                        t(language, "PIN tidak sama. Ulangi.", "PINs don't match. Try again.")
                    else -> {
                        controller.prefs.setPin(pin)
                        controller.pinUnlocked = true
                        controller.bump()
                        controller.showToast(t(language, "PIN disimpan.", "PIN saved."))
                        onDismiss()
                    }
                }
            }) {
                Text(t(language, "Simpan", "Save"), color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}
