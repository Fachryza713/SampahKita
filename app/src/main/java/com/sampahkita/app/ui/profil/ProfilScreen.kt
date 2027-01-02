package com.sampahkita.app.ui.profil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.BuildConfig
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.User
import com.sampahkita.app.ui.components.AvatarProfil
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KartuUtama
import com.sampahkita.app.ui.components.LogoSampahKita
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import kotlinx.coroutines.launch

// Halaman Profil: data akun, menu akun, tentang aplikasi, dan tombol keluar.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilScreen(
    onLogoutSelesai: () -> Unit,
    onEditProfil: () -> Unit,
    onUbahPassword: () -> Unit,
    /** Pesan dari layar lain (mis. "Profil berhasil diperbarui") untuk ditampilkan sekali. */
    pesanHasil: String? = null,
    onPesanHasilDitampilkan: () -> Unit = {},
    viewModel: ProfilViewModel = viewModel(factory = ProfilViewModel.Factory),
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialogTentang by rememberSaveable { mutableStateOf(false) }
    var dialogKeluar by rememberSaveable { mutableStateOf(false) }
    val sedangMengisiData by viewModel.sedangMengisiData.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }

    LaunchedEffect(pesanHasil) {
        val pesan = pesanHasil ?: return@LaunchedEffect
        onPesanHasilDitampilkan()
        // Di scope layar, bukan effect ini: effect dibatalkan begitu pesanHasil dikosongkan.
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Profil") }, colors = warnaBarAtas()) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            HeaderProfil(user)

            JudulBagian("Akun")
            KartuBagian {
                BarisMenu(Icons.Outlined.Edit, "Edit Profil", onClick = onEditProfil)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                BarisMenu(Icons.Outlined.Lock, "Ubah Password", onClick = onUbahPassword)
            }

            // Kontrol tema hanya ada di ikon TopAppBar Beranda (fitur 02), tidak di Profil.
            JudulBagian("Tentang")
            KartuBagian {
                BarisMenu(Icons.Outlined.Info, "Tentang SampahKita", onClick = { dialogTentang = true })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                BarisMenu(
                    icon = Icons.Outlined.PhoneAndroid,
                    judul = "Versi aplikasi",
                    nilai = viewModel.versiAplikasi,
                )
            }

            // Alat pengembang: isi kategori & Bank Sampah awal ke Firestore (fitur 12).
            if (BuildConfig.DEBUG && user?.role == Role.PETUGAS) {
                JudulBagian("Pengembang")
                KartuBagian {
                    BarisMenu(
                        icon = Icons.Outlined.CloudUpload,
                        judul = if (sedangMengisiData) "Mengisi data awal…" else "Isi Data Awal",
                        onClick = viewModel::mulaiIsiDataAwal.takeUnless { sedangMengisiData },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = { dialogKeluar = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Keluar")
            }
        }
    }

    if (dialogTentang) {
        AlertDialog(
            onDismissRequest = { dialogTentang = false },
            icon = { LogoSampahKita(48.dp) },
            title = { Text("Tentang SampahKita") },
            text = {
                Column {
                    Text(
                        "SampahKita adalah aplikasi bank sampah digital. Nasabah dapat mencari Bank Sampah " +
                            "terdekat, mengecek harga sampah harian, membuat tiket setor, dan memantau tabungan. " +
                            "Petugas memindai tiket, menimbang sampah, dan memvalidasi pencairan saldo.",
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Anggota kelompok:", fontWeight = FontWeight.SemiBold)
                    ANGGOTA_KELOMPOK.forEach { Text("• $it") }
                }
            },
            confirmButton = { TextButton(onClick = { dialogTentang = false }) { Text("Tutup") } },
        )
    }

    if (dialogKeluar) {
        AlertDialog(
            onDismissRequest = { dialogKeluar = false },
            title = { Text("Keluar dari akun?") },
            text = { Text("Kamu perlu masuk lagi untuk menggunakan SampahKita.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogKeluar = false
                        viewModel.logout(onLogoutSelesai)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Keluar") }
            },
            dismissButton = { TextButton(onClick = { dialogKeluar = false }) { Text("Batal") } },
        )
    }
}

// Kartu atas: foto, nama, email, dan peran.
@Composable
private fun HeaderProfil(user: User?) {
    KartuUtama(Modifier.padding(top = 4.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            if (user != null) {
                AvatarProfil(
                    uid = user.id,
                    nama = user.nama,
                    fotoVersi = user.fotoVersi,
                    size = 88.dp,
                    modifier = Modifier.border(3.dp, LocalContentColor.current, CircleShape),
                )
            } else {
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = user?.nama.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = user?.email.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (user != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (user.role == Role.PETUGAS) "Petugas" else "Nasabah",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// Judul kecil di atas setiap kelompok menu.
@Composable
private fun JudulBagian(teks: String) {
    Text(
        text = teks,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 4.dp),
    )
}

// Kartu pembungkus satu kelompok menu.
@Composable
private fun KartuBagian(content: @Composable () -> Unit) {
    Kartu(
        modifier = Modifier.fillMaxWidth(),
    ) { content() }
}

// Satu baris menu: bisa diketuk, atau hanya menampilkan nilai.
@Composable
private fun BarisMenu(
    icon: ImageVector,
    judul: String,
    nilai: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ListItem(
        headlineContent = { Text(judul) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = {
            when {
                nilai != null -> Text(nilai, color = MaterialTheme.colorScheme.onSurfaceVariant)
                onClick != null -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

