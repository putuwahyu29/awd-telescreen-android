package com.awd.telescreen

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.awd.telescreen.data.Prefs
import com.awd.telescreen.td.TdManager
import com.awd.telescreen.ui.AppController
import com.awd.telescreen.ui.AppRoot
import com.awd.telescreen.ui.TeleScreenTheme

class MainActivity : ComponentActivity() {

    companion object {
        /** Diisi pemutar video (HP) untuk PiP otomatis saat aplikasi ditinggalkan. */
        @Volatile
        var pipHandler: (() -> Unit)? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Penangkap error awal: kegagalan startup ditampilkan di layar
        // (bukan force close tanpa penjelasan) agar bisa dilaporkan.
        try {
            startApp()
        } catch (error: Throwable) {
            showStartupError(error)
        }
    }

    private fun startApp() {
        enableEdgeToEdge()
        val prefs = Prefs(this)
        val isTv = isTelevision(this)
        setContent {
            val controller = remember { AppController(prefs, isTv) }
            // TDLib dimulai sesudah frame pertama tampil, dan hanya bila
            // kredensial sudah ada; layar setup tidak memuat library native.
            LaunchedEffect(Unit) {
                runCatching { TdManager.init(this@MainActivity, prefs) }
                    .onFailure { showStartupError(it) }
            }
            TeleScreenTheme(
                themeMode = controller.themeMode,
                isTv = controller.isTv,
                language = controller.language
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    AppRoot(controller)
                }
            }
        }
    }

    private fun showStartupError(error: Throwable) {
        val text = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(48, 96, 48, 48)
            text = "TeleScreen gagal dibuka.\n\n" +
                "Kirim tangkapan layar ini ke pengembang:\n\n" +
                error.stackTraceToString()
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(7, 11, 20))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(text)
        }
        setContentView(scroll)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pipHandler?.invoke()
    }

    private fun isTelevision(context: Context): Boolean {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
}
