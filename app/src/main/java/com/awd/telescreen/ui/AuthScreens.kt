package com.awd.telescreen.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.awd.telescreen.data.CredentialsGate
import com.awd.telescreen.data.LoginFlow
import com.awd.telescreen.data.LoginMethod
import com.awd.telescreen.td.AuthState
import com.awd.telescreen.td.TdException
import com.awd.telescreen.td.TdManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun humanError(error: Throwable, strings: Strings): String {
    val message = (error as? TdException)?.message ?: error.message ?: ""
    return when {
        message.contains("PHONE_CODE_EXPIRED") -> strings.codeExpired
        message.contains("PHONE_CODE_INVALID") -> strings.codeInvalid
        message.contains("Connection error", ignoreCase = true) -> strings.connectionError
        message.contains("PASSWORD_HASH_INVALID") -> strings.passwordInvalid
        message.contains("PHONE_NUMBER_INVALID") -> strings.phoneInvalid
        message.contains("FLOOD_WAIT") -> strings.floodWait
        message.contains("API_ID_INVALID") || message.contains("API_HASH_INVALID") ->
            strings.apiIdInvalidRemote
        message.contains("PHONE_NUMBER_BANNED") ->
            "Nomor ini diblokir Telegram. / This number is banned by Telegram."
        // Jangan tampilkan pesan mentah TDLib ke pengguna.
        message.contains("LOGIN_STATE_NOT_READY") ||
            message.contains("unexpected", ignoreCase = true) ->
            strings.loginStateNotReady
        else -> strings.errorGeneric
    }
}

@Composable
private fun AuthScaffold(
    controller: AppController,
    content: @Composable () -> Unit
) {
    val strings = LocalStrings.current
    val isTv = controller.isTv
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = if (isTv) 64.dp else 20.dp,
                vertical = if (isTv) 40.dp else 28.dp
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = if (isTv) 640.dp else 440.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // HP ringkas seperti aplikasi matang; TV lebih besar untuk 10-foot.
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(if (isTv) 18.dp else 12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(if (isTv) 14.dp else 9.dp)
            ) {
                AppIcon(
                    IconKind.PLAY, MaterialTheme.colorScheme.onPrimary,
                    size = if (isTv) 36.dp else 22.dp
                )
            }
            Spacer(Modifier.height(if (isTv) 16.dp else 12.dp))
            Text(
                strings.appName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                strings.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(if (isTv) 28.dp else 22.dp))
            content()
            Spacer(Modifier.height(if (isTv) 24.dp else 18.dp))
            Text(
                strings.notAffiliated,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    text = strings.indonesian,
                    selected = controller.language == "id",
                    onClick = {
                        controller.language = "id"
                        controller.prefs.language = "id"
                    }
                )
                FilterChip(
                    text = strings.english,
                    selected = controller.language == "en",
                    onClick = {
                        controller.language = "en"
                        controller.prefs.language = "en"
                    }
                )
            }
        }
    }
}

@Composable
private fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        modifier = modifier.fillMaxWidth().then(
            if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
fun SetupScreen(
    controller: AppController,
    isEditing: Boolean,
    onDone: () -> Unit,
    onCancel: (() -> Unit)?,
    initialError: String? = null
) {
    val strings = LocalStrings.current
    var apiIdText by remember {
        mutableStateOf(if (controller.prefs.apiId > 0) controller.prefs.apiId.toString() else "")
    }
    var apiHashText by remember { mutableStateOf(controller.prefs.apiHash) }
    var error by remember(initialError) { mutableStateOf(initialError) }
    var saving by remember { mutableStateOf(false) }
    val context = LocalContext.current

    AuthScaffold(controller) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(if (controller.isTv) 28.dp else 20.dp)) {
                Text(
                    strings.setupTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    strings.setupIntro,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                listOf(
                    strings.setupStep1, strings.setupStep2,
                    strings.setupStep3, strings.setupStep4
                ).forEach { step ->
                    Text(
                        step,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                val uriHandler = LocalUriHandler.current
                val clipboard = LocalClipboardManager.current
                SecondaryButton(
                    text = t(
                        controller.language,
                        "Buka my.telegram.org",
                        "Open my.telegram.org"
                    ),
                    icon = IconKind.EXTERNAL,
                    onClick = {
                        runCatching { uriHandler.openUri("https://my.telegram.org") }
                    }
                )
                Spacer(Modifier.height(20.dp))
                AppTextField(
                    value = apiIdText,
                    onValueChange = { apiIdText = CredentialsGate.normalizeApiId(it) },
                    label = strings.apiIdLabel,
                    placeholder = strings.apiIdHint,
                    keyboardType = KeyboardType.Number
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = t(controller.language, "Tempel api_id", "Paste api_id"),
                    icon = IconKind.LINK,
                    onClick = {
                        clipboard.getText()?.text?.let { CredentialsGate.normalizeApiId(it) }
                            ?.takeIf { it.isNotEmpty() }?.let { apiIdText = it }
                    }
                )
                Spacer(Modifier.height(14.dp))
                AppTextField(
                    value = apiHashText,
                    onValueChange = { apiHashText = CredentialsGate.normalizeApiHash(it) },
                    label = strings.apiHashLabel,
                    placeholder = strings.apiHashHint,
                    isPassword = true
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = t(controller.language, "Tempel api_hash", "Paste api_hash"),
                    icon = IconKind.LINK,
                    onClick = {
                        clipboard.getText()?.text?.let { CredentialsGate.normalizeApiHash(it) }
                            ?.takeIf { it.isNotEmpty() }?.let { apiHashText = it }
                    }
                )
                if (error != null) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryButton(
                        text = if (saving) strings.connecting else strings.saveAndContinue,
                        icon = IconKind.CHECK,
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val apiId = apiIdText.toIntOrNull() ?: 0
                            val apiHash = CredentialsGate.normalizeApiHash(apiHashText)
                            if (!CredentialsGate.isValid(apiId, apiHash)) {
                                error = strings.credentialsInvalid
                            } else {
                                saving = true
                                error = null
                                val saved = runCatching {
                                    controller.prefs.saveCredentials(apiId, apiHash)
                                }.getOrDefault(false)
                                if (!saved || !controller.prefs.hasCredentials) {
                                    saving = false
                                    error = t(
                                        controller.language,
                                        "Kredensial gagal disimpan terenkripsi di perangkat ini. Coba lagi.",
                                        "Could not store credentials encrypted on this device. Please try again."
                                    )
                                } else {
                                    // Pindah ke layar login digerakkan authState
                                    // (Connecting -> WaitPhone/WaitQr); bila Telegram
                                    // menolak, setup tampil lagi dengan pesan alasannya.
                                    TdManager.applyCredentials(context, controller.prefs)
                                    onDone()
                                }
                            }
                        }
                    )
                    if (onCancel != null) {
                        SecondaryButton(text = strings.cancel, onClick = onCancel)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    strings.credentialsSavedLocal,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isEditing) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        t(
                            controller.language,
                            "Mengubah kredensial akan memulai ulang koneksi Telegram; Anda mungkin perlu masuk lagi.",
                            "Changing credentials restarts the Telegram connection; you may need to sign in again."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    controller: AppController,
    authState: AuthState,
    onEditCredentials: () -> Unit
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    // TV: QR paling mudah. HP: nomor HP. QR tidak diminta sebelum
    // tab QR benar-benar dipilih/ditampilkan.
    var tab by remember {
        mutableStateOf(
            if (LoginFlow.defaultMethod(controller.isTv) == LoginMethod.QR) 0 else 1
        )
    } // 0 = QR, 1 = nomor HP
    var phone by remember { mutableStateOf("+62") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Tab terpilih menggerakkan state TDLib: QR diminta hanya saat tab
    // QR tampil; pindah ke nomor HP sesudah QR terlanjur diminta (termasuk
    // state QR sisa dari versi lama) memulihkan state lewat klien baru.
    LaunchedEffect(tab) {
        val method = if (tab == 0) LoginMethod.QR else LoginMethod.PHONE
        if (method == LoginMethod.PHONE && authState !is AuthState.WaitQr) return@LaunchedEffect
        busy = true
        error = null
        runCatching { TdManager.selectLoginMethod(method) }
            .onFailure { error = humanError(it, strings) }
        busy = false
    }
    // State QR bisa tiba belakangan (sisa sesi lama) saat tab nomor HP
    // sudah tampil: pulihkan tanpa menunggu pengguna menekan apa pun.
    LaunchedEffect(authState) {
        if (tab == 1 && authState is AuthState.WaitQr && !busy) {
            busy = true
            error = null
            runCatching { TdManager.selectLoginMethod(LoginMethod.PHONE) }
                .onFailure { error = humanError(it, strings) }
            busy = false
        }
    }

    AuthScaffold(controller) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(if (controller.isTv) 28.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    strings.loginTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(20.dp))

                when (authState) {
                    is AuthState.Connecting, AuthState.Closed -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (authState is AuthState.Closed) strings.sessionClosed
                            else strings.connecting,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    is AuthState.WaitCode -> {
                        Text(
                            strings.codeSentTo,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (authState.phoneNumber.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                authState.phoneNumber,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        AppTextField(
                            value = code,
                            onValueChange = { code = it.filter { c -> c.isDigit() } },
                            label = strings.codeLabel,
                            placeholder = "12345",
                            keyboardType = KeyboardType.NumberPassword
                        )
                        Spacer(Modifier.height(18.dp))
                        PrimaryButton(
                            text = if (busy) strings.waitingTelegram else strings.verifyCode,
                            icon = IconKind.CHECK,
                            enabled = !busy && code.length >= 3,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                busy = true; error = null
                                scope.launch {
                                    runCatching { TdManager.submitCode(code) }
                                        .onFailure { error = humanError(it, strings) }
                                    busy = false
                                }
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        SecondaryButton(
                            text = strings.loginWithQrInstead,
                            icon = IconKind.PHONE,
                            enabled = !busy,
                            // Cukup pindah tab; LaunchedEffect(tab) yang
                            // menggerakkan state TDLib (restart + minta QR).
                            onClick = { tab = 0; error = null }
                        )
                    }
                    is AuthState.WaitPassword -> {
                        Text(
                            strings.passwordLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (authState.hint.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${strings.passwordHintPrefix} ${authState.hint}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        AppTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = strings.passwordLabel,
                            placeholder = "••••••••",
                            isPassword = true,
                            keyboardType = KeyboardType.Password
                        )
                        Spacer(Modifier.height(18.dp))
                        PrimaryButton(
                            text = strings.verifyPassword,
                            icon = IconKind.LOCK,
                            enabled = !busy && password.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                busy = true; error = null
                                scope.launch {
                                    runCatching { TdManager.submitPassword(password) }
                                        .onFailure { error = humanError(it, strings) }
                                    busy = false
                                }
                            }
                        )
                    }
                    is AuthState.Unsupported -> {
                        Text(
                            t(
                                controller.language,
                                "Akun ini membutuhkan langkah tambahan (${authState.description}) yang belum didukung v0.1. Selesaikan dulu di aplikasi Telegram resmi, lalu coba masuk lagi di sini.",
                                "This account needs an extra step (${authState.description}) not supported in v0.1 yet. Finish it in the official Telegram app first, then sign in here again."
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                text = strings.loginQrTab,
                                icon = IconKind.QR,
                                selected = tab == 0,
                                onClick = { tab = 0; error = null }
                            )
                            FilterChip(
                                text = strings.loginPhoneTab,
                                icon = IconKind.PHONE,
                                selected = tab == 1,
                                onClick = { tab = 1; error = null }
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        if (tab == 0) {
                            val link = (authState as? AuthState.WaitQr)?.link ?: ""
                            if (link.isBlank()) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    strings.waitingTelegram,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                QrImage(link)
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    strings.loginQrInstruction,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    strings.loginQrLinkLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    link,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            SecondaryButton(
                                text = strings.loginQrRefresh,
                                icon = IconKind.REFRESH,
                                enabled = !busy,
                                onClick = {
                                    busy = true; error = null
                                    scope.launch {
                                        runCatching { TdManager.refreshQrLogin() }
                                            .onFailure { error = humanError(it, strings) }
                                        busy = false
                                    }
                                }
                            )
                        } else {
                            AppTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = strings.phoneLabel,
                                placeholder = strings.phoneHint,
                                keyboardType = KeyboardType.Phone
                            )
                            Spacer(Modifier.height(18.dp))
                            if (authState is AuthState.WaitQr || authState is AuthState.Connecting) {
                                Text(
                                    strings.preparingPhoneLogin,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                            }
                            PrimaryButton(
                                text = if (busy) strings.sendingCode else strings.sendCode,
                                icon = IconKind.SEND,
                                enabled = !busy && phone.length >= 8,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    busy = true; error = null
                                    scope.launch {
                                        runCatching { TdManager.submitPhone(phone) }
                                            .onFailure { error = humanError(it, strings) }
                                        busy = false
                                    }
                                }
                            )
                        }
                    }
                }

                if (error != null) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(22.dp))
                SecondaryButton(
                    text = strings.changeCredentials,
                    icon = IconKind.SETTINGS,
                    onClick = onEditCredentials
                )
            }
        }
    }
}

@Composable
private fun QrImage(link: String) {
    var bitmap by remember(link) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(link) {
        bitmap = withContext(Dispatchers.Default) { makeQrBitmap(link, 720) }
    }
    Box(
        modifier = Modifier
            .size(300.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "QR login Telegram",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(color = Color(0xFF0277BD))
        }
    }
}

fun makeQrBitmap(content: String, size: Int): Bitmap? {
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK
                else android.graphics.Color.WHITE)
            }
        }
        bitmap
    }.getOrNull()
}
