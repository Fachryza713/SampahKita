package com.sampahkita.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.navigation.AppNavHost
import com.sampahkita.app.navigation.ruteAwal
import com.sampahkita.app.notifikasi.EXTRA_BUKA_NOTIFIKASI
import com.sampahkita.app.ui.components.NamaSampahKita
import com.sampahkita.app.ui.splash.LocalPembukaSelesai
import com.sampahkita.app.ui.splash.LogoMenunggu
import com.sampahkita.app.ui.splash.SplashAnimasi
import com.sampahkita.app.ui.theme.SampahKitaTheme
import com.sampahkita.app.ui.theme.ThemeViewModel
import com.sampahkita.app.ui.theme.isDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Pintu masuk aplikasi. Hanya ada satu Activity; semua halaman dibuat dengan Compose dan dipasang di sini.
class MainActivity : ComponentActivity() {

    // Menyimpan pilihan tema terang/gelap selama aplikasi terbuka.
    private val themeViewModel: ThemeViewModel by viewModels { ThemeViewModel.Factory }

    /** true jika dibuka dari pop-up notifikasi; AppNavHost lalu membuka halaman Notifikasi. */
    private val bukaNotifikasi = MutableStateFlow(false)

    /** false selama splash sistem harus tetap tampil. */
    private var temaSiap = false

    /**
     * Rute layar pertama; null selama status sesi belum diketahui. Diisi sekali saja, karena
     * startDestination tidak boleh berubah setelah AppNavHost tampil.
     */
    private var tujuanAwal by mutableStateOf<String?>(null)

    // Urutan saat aplikasi dibuka: splash sistem, muat tema, animasi pembuka, lalu halaman pertama sesuai status login.
    override fun onCreate(savedInstanceState: Bundle?) {
        // Wajib sebelum super.onCreate: memasang tema splash lalu menggantinya dengan Theme.SampahKita.
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !temaSiap }
        // savedInstanceState != null: dibuat ulang (mis. rotasi), permintaan sudah ditangani.
        if (savedInstanceState == null) periksaIntent(intent)
        // Animasi pembuka hanya saat aplikasi dibuka dari awal: tidak saat dibuat ulang (rotasi,
        // kembali dari Recent Apps) dan tidak saat dibuka dari pop-up notifikasi. isTaskRoot: jika
        // aplikasi dibuka dari notifikasi lalu ikonnya diketuk, Android menumpuk Activity baru di
        // task yang sama; itu juga bukan pembukaan dari awal.
        val putarAnimasi = savedInstanceState == null && isTaskRoot && !bukaNotifikasi.value
        enableEdgeToEdge()
        // Splash sistem (polos) hanya ditahan sampai tema tersimpan dimuat, supaya animasi langsung
        // memakai tema yang benar. Status sesi (login, role, perlu lengkapi profil) ditunggu sambil
        // animasi berjalan; layar pertama (Login / Beranda / Beranda Petugas / Lengkapi Profil)
        // baru masuk setelah tujuanAwal terisi.
        lifecycleScope.launch {
            themeViewModel.sudahDimuat.first { it }
            tampilkanKonten(putarAnimasi)
            temaSiap = true
            tujuanAwal = ruteAwal(statusSesiAwal())
        }
    }

    /**
     * Status sesi tersimpan (null = belum diketahui). Biasanya instan dari cache Firestore;
     * dibatasi waktu agar animasi pembuka tidak menggantung bila profil belum pernah tersimpan di
     * HP dan jaringan bermasalah (jatuh ke Login).
     */
    private suspend fun statusSesiAwal(): StatusSesi? {
        val status = withTimeoutOrNull(BATAS_TUNGGU_SESI_MS) {
            (application as SampahKitaApp).container.authRepository.statusSesi.first()
        }
        if (status == null) Log.w(TAG, "Status login belum diketahui setelah $BATAS_TUNGGU_SESI_MS ms")
        return status
    }

    // Dipanggil saat pop-up notifikasi diketuk ketika aplikasi sudah terbuka.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        periksaIntent(intent)
    }

    // Cek apakah aplikasi dibuka dari pop-up notifikasi. Dibuka ulang dari Recent Apps tidak dihitung.
    private fun periksaIntent(intent: Intent?) {
        val dariRiwayat = ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (intent?.getBooleanExtra(EXTRA_BUKA_NOTIFIKASI, false) == true && !dariRiwayat) {
            bukaNotifikasi.value = true
        }
    }

    // Memasang seluruh tampilan: tema, animasi pembuka, lalu AppNavHost yang mengatur perpindahan halaman.
    private fun tampilkanKonten(putarAnimasi: Boolean) {
        setContent {
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val bukaHalamanNotifikasi by bukaNotifikasi.collectAsStateWithLifecycle()
            val online by (application as SampahKitaApp).container.statusKoneksi.online.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDarkTheme()
            var pembukaSelesai by remember { mutableStateOf(!putarAnimasi) }

            // Ikon status bar & navigation bar mengikuti tema aplikasi, bukan tema sistem.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            SampahKitaTheme(darkTheme = darkTheme) {
                Box {
                    SplashAnimasi(
                        putar = putarAnimasi,
                        siap = tujuanAwal != null,
                        temaGelap = darkTheme,
                        nama = {
                            NamaSampahKita()
                            // SplashAnimasi membuang slot nama tepat saat animasi selesai.
                            DisposableEffect(Unit) { onDispose { pembukaSelesai = true } }
                        },
                        konten = {
                            tujuanAwal?.let { tujuan ->
                                CompositionLocalProvider(LocalPembukaSelesai provides pembukaSelesai) {
                                    AppNavHost(
                                        authRepository = (application as SampahKitaApp).container.authRepository,
                                        startDestination = tujuan,
                                        themeMode = themeMode,
                                        onThemeModeChange = themeViewModel::setThemeMode,
                                        bukaNotifikasi = bukaHalamanNotifikasi,
                                        onBukaNotifikasiSelesai = { bukaNotifikasi.value = false },
                                        online = online,
                                    )
                                }
                            }
                        },
                    )
                    if (!putarAnimasi && tujuanAwal == null) LogoMenunggu()
                }
            }
        }
    }

    // Label Logcat, batas tunggu status login, dan warna bawaan navigation bar.
    private companion object {
        const val TAG = "MainActivity"
        const val BATAS_TUNGGU_SESI_MS = 10_000L

        // Nilai bawaan androidx.activity untuk scrim navigation bar 3-tombol.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
