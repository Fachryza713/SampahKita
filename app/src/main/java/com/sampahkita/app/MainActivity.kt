package com.sampahkita.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sampahkita.app.navigation.AppNavHost
import com.sampahkita.app.notifikasi.EXTRA_BUKA_NOTIFIKASI
import com.sampahkita.app.ui.theme.SampahKitaTheme
import com.sampahkita.app.ui.theme.ThemeViewModel
import com.sampahkita.app.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels { ThemeViewModel.Factory }

    /** true jika dibuka dari pop-up notifikasi; AppNavHost lalu membuka halaman Notifikasi. */
    private val bukaNotifikasi = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // savedInstanceState != null: dibuat ulang (mis. rotasi), permintaan sudah ditangani.
        if (savedInstanceState == null) periksaIntent(intent)
        enableEdgeToEdge()
        // Tunda UI sampai pilihan tema terbaca dari DataStore, supaya frame pertama
        // langsung memakai tema tersimpan (tanpa kilasan tema sistem saat dibuka ulang).
        lifecycleScope.launch {
            themeViewModel.sudahDimuat.first { it }
            tampilkanKonten()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        periksaIntent(intent)
    }

    private fun periksaIntent(intent: Intent?) {
        val dariRiwayat = ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (intent?.getBooleanExtra(EXTRA_BUKA_NOTIFIKASI, false) == true && !dariRiwayat) {
            bukaNotifikasi.value = true
        }
    }

    private fun tampilkanKonten() {
        setContent {
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val bukaHalamanNotifikasi by bukaNotifikasi.collectAsStateWithLifecycle()
            val online by (application as SampahKitaApp).container.statusKoneksi.online.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDarkTheme()

            // Ikon status bar & navigation bar mengikuti tema aplikasi, bukan tema sistem.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            SampahKitaTheme(darkTheme = darkTheme) {
                AppNavHost(
                    authRepository = (application as SampahKitaApp).container.authRepository,
                    themeMode = themeMode,
                    onThemeModeChange = themeViewModel::setThemeMode,
                    bukaNotifikasi = bukaHalamanNotifikasi,
                    onBukaNotifikasiSelesai = { bukaNotifikasi.value = false },
                    online = online,
                )
            }
        }
    }

    private companion object {
        // Nilai bawaan androidx.activity untuk scrim navigation bar 3-tombol.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
