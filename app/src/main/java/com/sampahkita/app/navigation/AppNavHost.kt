package com.sampahkita.app.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.preferences.ThemeMode
import com.sampahkita.app.ui.components.BannerOffline
import com.sampahkita.app.ui.editprofil.EditProfilScreen
import com.sampahkita.app.ui.home.HomeScreen
import com.sampahkita.app.ui.katalog.KatalogScreen
import com.sampahkita.app.ui.lengkapiprofil.LengkapiProfilScreen
import com.sampahkita.app.ui.login.LoginScreen
import com.sampahkita.app.ui.lupapassword.LupaPasswordScreen
import com.sampahkita.app.ui.notifikasi.MintaIzinNotifikasi
import com.sampahkita.app.ui.notifikasi.NotifikasiScreen
import com.sampahkita.app.ui.notifikasi.TujuanNotifikasi
import com.sampahkita.app.ui.pencairan.PencairanScreen
import com.sampahkita.app.ui.peta.PetaScreen
import com.sampahkita.app.ui.petugas.home.HomePetugasScreen
import com.sampahkita.app.ui.petugas.katalog.KelolaKatalogScreen
import com.sampahkita.app.ui.petugas.rekap.RekapPetugasScreen
import com.sampahkita.app.ui.petugas.scan.ScanScreen
import com.sampahkita.app.ui.petugas.validasi.ValidasiPencairanScreen
import com.sampahkita.app.ui.profil.ProfilScreen
import com.sampahkita.app.ui.register.RegisterScreen
import com.sampahkita.app.ui.rekap.RekapScreen
import com.sampahkita.app.ui.tabungan.TabunganScreen
import com.sampahkita.app.ui.theme.isDarkTheme
import com.sampahkita.app.ui.theme.toggledThemeMode
import com.sampahkita.app.ui.tiket.TiketSetorScreen
import com.sampahkita.app.ui.ubahpassword.UbahPasswordScreen

/** Kunci SavedStateHandle entri Profil: pesan Snackbar dari layar Edit Profil / Ubah Password. */
private const val KUNCI_PESAN_PROFIL = "pesan_profil"

/** Route beranda sesuai peran. */
fun homeRouteFor(role: Role): String =
    if (role == Role.PETUGAS) Screen.HomePetugas.route else Screen.Home.route

/**
 * Layar pertama setelah splash: beranda sesuai peran jika sudah masuk, Lengkapi Profil untuk
 * akun Google baru, selain itu (termasuk status belum diketahui) Login.
 */
fun ruteAwal(status: StatusSesi?): String = when (status) {
    is StatusSesi.Masuk -> homeRouteFor(status.user.role)
    is StatusSesi.PerluLengkapiProfil -> Screen.LengkapiProfil.route
    StatusSesi.BelumMasuk, null -> Screen.Login.route
}

/** false untuk layar rekap milik peran lain: rekap khusus nasabah, rekap_petugas khusus petugas. */
fun bolehBuka(route: String, role: Role): Boolean = when (route) {
    Screen.Rekap.route -> role == Role.NASABAH
    Screen.RekapPetugas.route -> role == Role.PETUGAS
    else -> true
}

/** Layar sebelum masuk akun: halaman Notifikasi belum boleh dibuka di sini. */
private val ruteSebelumMasuk = setOf(
    Screen.Login.route,
    Screen.Register.route,
    Screen.LupaPassword.route,
)

// Peta perpindahan halaman: mendaftarkan semua halaman, menu bawah, banner offline, dan aturan halaman mana
// yang boleh dibuka.
@Composable
fun AppNavHost(
    authRepository: AuthRepository,
    /** Dari [ruteAwal]; ditentukan MainActivity selama splash sistem masih tampil. */
    startDestination: String,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    /** true jika aplikasi dibuka dari pop-up notifikasi sistem. */
    bukaNotifikasi: Boolean = false,
    onBukaNotifikasiSelesai: () -> Unit = {},
    /** false → banner offline di paling atas semua layar. */
    online: Boolean = true,
    navController: NavHostController = rememberNavController(),
) {
    val isDark = themeMode.isDarkTheme()
    // null = belum diketahui (sesaat sebelum emisi pertama).
    val statusSesi by remember(authRepository) { authRepository.statusSesi }
        .collectAsStateWithLifecycle(initialValue = null)
    val currentUser = (statusSesi as? StatusSesi.Masuk)?.user
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Buang bagian argumen opsional, mis. "tiket_setor?bankSampahId={...}" → "tiket_setor".
    val currentRoute = backStackEntry?.destination?.route?.substringBefore('?')

    val role = currentUser?.role
    val navItems = role?.let { navItemsFor(it) }.orEmpty()
    val showBottomBar = navItems.any { it.screen.route == currentRoute }

    // Akun Google baru wajib melengkapi profil dulu, dari layar mana pun. Layar Lengkapi Profil
    // ditutup otomatis saat profil tersimpan (→ beranda) atau saat logout (→ Login).
    LaunchedEffect(statusSesi, currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        when (val status = statusSesi) {
            is StatusSesi.PerluLengkapiProfil -> navController.gantiSemuaDengan(Screen.LengkapiProfil.route)
            is StatusSesi.Masuk -> if (route == Screen.LengkapiProfil.route) {
                navController.gantiSemuaDengan(homeRouteFor(status.user.role))
            }
            StatusSesi.BelumMasuk -> if (route == Screen.LengkapiProfil.route) {
                navController.gantiSemuaDengan(Screen.Login.route)
            }
            null -> Unit
        }
    }

    // Layar rekap milik peran lain tidak boleh dibuka: kembali ke beranda perannya.
    val ditolak = role != null && currentRoute != null && !bolehBuka(currentRoute, role)
    LaunchedEffect(ditolak) {
        if (ditolak) navController.gantiSemuaDengan(homeRouteFor(role))
    }

    // Dari pop-up notifikasi: tunggu sampai splash selesai dan user sudah masuk.
    LaunchedEffect(bukaNotifikasi, currentUser?.id, currentRoute) {
        if (!bukaNotifikasi || currentRoute == null) return@LaunchedEffect
        when {
            // Sesi sudah berakhir: abaikan permintaan.
            currentRoute == Screen.Login.route -> onBukaNotifikasiSelesai()
            currentUser != null && currentRoute !in ruteSebelumMasuk -> {
                navController.navigate(Screen.Notifikasi.route) { launchSingleTop = true }
                onBukaNotifikasiSelesai()
            }
        }
    }

    Scaffold(
        // Inset diurus oleh tiap layar; Scaffold ini hanya memberi ruang untuk banner offline dan
        // bottom bar. Banner ikut menempati status bar, jadi inset itu dianggap terpakai (lihat
        // consumeWindowInsets di NavHost) dan layar tidak memberi jarak status bar dua kali.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { BannerOffline(offline = !online) },
        bottomBar = {
            if (showBottomBar && role != null) {
                BottomNavBar(
                    items = navItems,
                    currentRoute = currentRoute,
                    onItemClick = { screen ->
                        navController.navigate(screen.route) {
                            popUpTo(homeRouteFor(role)) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            // ---------- Sebelum masuk akun ----------
            composable(Screen.Login.route) {
                LoginScreen(
                    onLoginBerhasil = { user ->
                        navController.navigate(homeRouteFor(user.role)) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onDaftar = {
                        navController.navigate(Screen.Register.route) { launchSingleTop = true }
                    },
                    onLupaPassword = {
                        navController.navigate(Screen.LupaPassword.route) { launchSingleTop = true }
                    },
                    onPerluLengkapiProfil = { navController.gantiSemuaDengan(Screen.LengkapiProfil.route) },
                )
            }
            composable(Screen.LengkapiProfil.route) {
                LengkapiProfilScreen(
                    onTersimpan = { user -> navController.gantiSemuaDengan(homeRouteFor(user.role)) },
                    onKeluar = { navController.gantiSemuaDengan(Screen.Login.route) },
                )
            }
            composable(Screen.LupaPassword.route) {
                LupaPasswordScreen(
                    onKembali = { navController.popBackStack(Screen.LupaPassword.route, inclusive = true) },
                )
            }
            composable(Screen.Register.route) {
                RegisterScreen(
                    onKembali = { navController.popBackStack() },
                    onDaftarBerhasil = { user ->
                        // Hapus Login & Daftar dari back stack.
                        navController.navigate(homeRouteFor(user.role)) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onPerluLengkapiProfil = { navController.gantiSemuaDengan(Screen.LengkapiProfil.route) },
                )
            }
            // ---------- Nasabah ----------
            composable(Screen.Home.route) {
                HomeScreen(
                    isDark = isDark,
                    onToggleTheme = { onThemeModeChange(toggledThemeMode(isDark)) },
                    onBukaNotifikasi = { navController.navigate(Screen.Notifikasi.route) { launchSingleTop = true } },
                    onBukaTiket = navController::bukaDropOffPass,
                    onNavigate = { tujuan ->
                        // Tujuan yang ada di bottom nav dibuka sebagai tab; sisanya ditumpuk biasa.
                        if (nasabahNavItems.any { it.screen == tujuan }) {
                            navController.navigate(tujuan.route) {
                                popUpTo(Screen.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        } else {
                            // Ketukan ganda tidak menumpuk layar yang sama dua kali.
                            navController.navigate(tujuan.route) { launchSingleTop = true }
                        }
                    },
                )
            }
            composable(Screen.Peta.route) {
                PetaScreen(
                    onSetorKeSini = { bankSampahId ->
                        navController.navigate(Screen.TiketSetor.createRoute(bankSampahId)) {
                            popUpTo(Screen.Home.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Screen.Katalog.route) {
                KatalogScreen(
                    onBack = { navController.popBackStack() },
                    onBuatTiket = { bankSampahId, items ->
                        navController.navigate(Screen.TiketSetor.createRoute(bankSampahId, items)) {
                            popUpTo(Screen.Home.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            // TiketSetor: bankSampahId & items opsional (dari Peta/Katalog), tiketId opsional (buka Drop-Off Pass).
            composable(
                route = Screen.TiketSetor.routePattern,
                arguments = listOf(
                    navArgument(Screen.TiketSetor.ARG_BANK_SAMPAH_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument(Screen.TiketSetor.ARG_ITEMS) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument(Screen.TiketSetor.ARG_TIKET_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                // Argumen dibaca TiketSetorViewModel lewat SavedStateHandle.
                TiketSetorScreen(
                    onKembaliKeBeranda = {
                        // popBackStack, bukan navigate + popUpTo + launchSingleTop ke Beranda: kombinasi
                        // itu membuat lifecycle Beranda tertahan di bawah STARTED, sehingga datanya
                        // (saldo, tiket aktif) berhenti diperbarui sampai layar lain dibuka di atasnya.
                        if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                            navController.gantiSemuaDengan(Screen.Home.route)
                        }
                    },
                )
            }
            composable(
                route = Screen.Tabungan.routePattern,
                arguments = listOf(
                    navArgument(Screen.Tabungan.ARG_TRANSAKSI_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument(Screen.Tabungan.ARG_TIKET_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                // Argumen dibaca TabunganViewModel lewat SavedStateHandle.
                TabunganScreen(
                    onBukaTiket = navController::bukaDropOffPass,
                    onLihatRekap = { navController.navigate(Screen.Rekap.route) { launchSingleTop = true } },
                    onSetorSampah = {
                        navController.navigate(Screen.TiketSetor.route) {
                            popUpTo(Screen.Home.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(Screen.Pencairan.route) {
                PencairanScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Rekap.route) {
                RekapScreen(onKembali = { navController.popBackStack(Screen.Rekap.route, inclusive = true) })
            }
            // ---------- Petugas ----------
            composable(Screen.HomePetugas.route) {
                HomePetugasScreen(
                    isDark = isDark,
                    onToggleTheme = { onThemeModeChange(toggledThemeMode(isDark)) },
                    onBukaNotifikasi = { navController.navigate(Screen.Notifikasi.route) { launchSingleTop = true } },
                    onScan = { navController.navigateTab(Screen.Scan.route, Screen.HomePetugas.route) },
                    onLihatRekap = { navController.navigate(Screen.RekapPetugas.route) { launchSingleTop = true } },
                    onLihatSemuaPencairan = {
                        navController.navigateTab(Screen.ValidasiPencairan.route, Screen.HomePetugas.route)
                    },
                )
            }
            composable(Screen.RekapPetugas.route) {
                RekapPetugasScreen(
                    onKembali = { navController.popBackStack(Screen.RekapPetugas.route, inclusive = true) },
                )
            }
            composable(Screen.Scan.route) { ScanScreen() }
            composable(Screen.KelolaKatalog.route) { KelolaKatalogScreen() }
            composable(Screen.ValidasiPencairan.route) { ValidasiPencairanScreen() }
            // ---------- Nasabah dan petugas ----------
            composable(Screen.Profil.route) { entry ->
                val pesanHasil by entry.savedStateHandle.getStateFlow<String?>(KUNCI_PESAN_PROFIL, null)
                    .collectAsStateWithLifecycle()
                ProfilScreen(
                    onEditProfil = { navController.navigate(Screen.EditProfil.route) { launchSingleTop = true } },
                    onUbahPassword = { navController.navigate(Screen.UbahPassword.route) { launchSingleTop = true } },
                    pesanHasil = pesanHasil,
                    onPesanHasilDitampilkan = { entry.savedStateHandle[KUNCI_PESAN_PROFIL] = null },
                    onLogoutSelesai = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                        navController.hapusStateTabTersimpan()
                    },
                )
            }
            composable(Screen.EditProfil.route) {
                // popBackStack(route, inclusive): tidak ikut menutup Profil jika dipanggil dua kali.
                EditProfilScreen(
                    onKembali = { navController.popBackStack(Screen.EditProfil.route, inclusive = true) },
                    onTersimpan = { pesan ->
                        navController.previousBackStackEntry?.savedStateHandle?.set(KUNCI_PESAN_PROFIL, pesan)
                        navController.popBackStack(Screen.EditProfil.route, inclusive = true)
                    },
                )
            }
            composable(Screen.Notifikasi.route) {
                NotifikasiScreen(
                    onKembali = { navController.popBackStack(Screen.Notifikasi.route, inclusive = true) },
                    onBuka = { tujuan -> navController.bukaTujuanNotifikasi(tujuan) },
                )
            }
            composable(Screen.UbahPassword.route) {
                UbahPasswordScreen(
                    onKembali = { navController.popBackStack(Screen.UbahPassword.route, inclusive = true) },
                    onBerhasil = { pesan ->
                        navController.previousBackStackEntry?.savedStateHandle?.set(KUNCI_PESAN_PROFIL, pesan)
                        navController.popBackStack(Screen.UbahPassword.route, inclusive = true)
                    },
                )
            }
        }

        // Android 13+: minta izin notifikasi sekali, setelah login (di beranda).
        if (role != null && currentRoute == homeRouteFor(role)) {
            MintaIzinNotifikasi(role)
        }
    }
}

/**
 * Buka halaman terkait notifikasi sebagai tab bottom nav. Halaman Notifikasi ikut ditutup
 * (popUpTo beranda tanpa saveState), jadi tombol kembali mengarah ke beranda.
 */
private fun NavHostController.bukaTujuanNotifikasi(tujuan: TujuanNotifikasi) {
    val (route, beranda) = when (tujuan) {
        is TujuanNotifikasi.DetailTransaksi ->
            Screen.Tabungan.createRoute(tujuan.transaksiId, tujuan.tiketId) to Screen.Home.route
        TujuanNotifikasi.Tiket -> Screen.TiketSetor.route to Screen.Home.route
        TujuanNotifikasi.ValidasiPencairan -> Screen.ValidasiPencairan.route to Screen.HomePetugas.route
    }
    navigate(route) {
        popUpTo(beranda)
        launchSingleTop = true
    }
}

/**
 * Buang state tab yang disimpan `saveState` (beserta ViewModel-nya) saat logout, supaya akun
 * berikutnya tidak melihat layar/data sesi lama ketika tab dibuka dengan `restoreState`.
 *
 * Rute beranda sengaja dilewati: state yang dipetakan ke beranda selalu diawali layar lain
 * (mis. Katalog), dan ikut terhapus saat rute layar itu dibersihkan. Memanggil
 * clearBackStack(beranda) justru akan memulihkan layar tersebut tanpa bisa mem-pop-nya.
 */
private fun NavHostController.hapusStateTabTersimpan() {
    val dilewati = setOf(Screen.Login.route, Screen.Home.route, Screen.HomePetugas.route)
    graph.filter { it.route?.substringBefore('?') !in dilewati }
        .forEach { clearBackStack(it.id) }
}

/**
 * Buka [route] sebagai satu-satunya layar di back stack. Diabaikan jika sudah di sana, karena
 * layar dan pemantau status sesi bisa meminta perpindahan yang sama hampir bersamaan.
 */
private fun NavHostController.gantiSemuaDengan(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/**
 * Nasabah: buka Drop-Off Pass (QR) tiket [tiketId] di tab Setor. Tanpa restoreState, agar argumen
 * tiketId dipakai dan bukan tiket yang tersimpan di state tab sebelumnya (sama seperti dari Peta).
 */
private fun NavHostController.bukaDropOffPass(tiketId: String) {
    navigate(Screen.TiketSetor.createRoute(tiketId = tiketId)) {
        popUpTo(Screen.Home.route) { saveState = true }
        launchSingleTop = true
    }
}

/** Buka route sebagai tab bottom nav (state tab lain tetap tersimpan). */
private fun NavHostController.navigateTab(route: String, homeRoute: String) {
    navigate(route) {
        popUpTo(homeRoute) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
