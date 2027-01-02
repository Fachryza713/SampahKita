package com.sampahkita.app.ui.editprofil

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.foto.buatUriKamera
import com.sampahkita.app.data.foto.hapusBerkasKamera
import com.sampahkita.app.data.koneksi.PESAN_BUTUH_KONEKSI
import com.sampahkita.app.ui.components.AvatarProfil
import com.sampahkita.app.ui.components.KartuFormulir
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.PesanButuhKoneksi
import com.sampahkita.app.ui.components.SkeletonBox
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.register.FieldTeks
import com.sampahkita.app.ui.register.StatusUsername
import com.sampahkita.app.ui.register.TampilHurufKecil
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ukuran avatar besar di Edit Profil. */
private val UKURAN_AVATAR = 96.dp

// Halaman Edit Profil: ganti foto, nama, username, dan no. HP.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfilScreen(
    onKembali: () -> Unit,
    /** Dipanggil sekali setelah tersimpan, dengan pesan untuk Snackbar di layar sebelumnya. */
    onTersimpan: (pesan: String) -> Unit,
    viewModel: EditProfilViewModel = viewModel(factory = EditProfilViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    var dialogBuang by rememberSaveable { mutableStateOf(false) }
    var sheetFoto by rememberSaveable { mutableStateOf(false) }
    var dialogHapusFoto by rememberSaveable { mutableStateOf(false) }
    val adaYangBelumDisimpan = state.adaYangBelumDisimpan
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Tampilkan pesan di bawah layar; pesan lama langsung diganti.
    fun tampilkan(pesan: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }

    // Galeri: Photo Picker, tanpa izin penyimpanan.
    val pilihGaleri = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onFotoDipilih(uri.toString())
    }
    // Kamera: file sementara di cacheDir lewat FileProvider. Disimpan sebagai teks agar selamat
    // jika Activity dibuat ulang selama aplikasi kamera terbuka.
    var uriKamera by rememberSaveable { mutableStateOf<String?>(null) }
    val ambilFoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { berhasil ->
        val uri = uriKamera
        uriKamera = null
        if (berhasil && uri != null) viewModel.onFotoDipilih(uri) else hapusBerkasKamera(context)
    }

    // Buka aplikasi kamera HP; hasil fotonya disimpan ke file sementara.
    fun bukaKamera() {
        val uri = buatUriKamera(context)
        uriKamera = uri.toString()
        try {
            ambilFoto.launch(uri)
        } catch (e: ActivityNotFoundException) {
            uriKamera = null
            hapusBerkasKamera(context)
            tampilkan("Aplikasi kamera tidak ditemukan")
        }
    }

    // Manifest mendeklarasikan izin CAMERA (pemindai QR petugas), sehingga intent kamera ditolak
    // sistem (SecurityException) jika izin itu belum diberikan. Minta dulu; ditolak → sarankan galeri.
    val mintaIzinKamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { diberikan ->
        if (diberikan) {
            bukaKamera()
        } else {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val hasil = snackbarHostState.showSnackbar(
                    message = "Izin kamera ditolak. Pilih foto dari galeri saja.",
                    actionLabel = "Galeri",
                    duration = SnackbarDuration.Long,
                )
                if (hasil == SnackbarResult.ActionPerformed) {
                    pilihGaleri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }
    LaunchedEffect(state.tersimpan) {
        if (state.tersimpan) onTersimpan(PESAN_PROFIL_DIPERBARUI)
    }

    // Tombol kembali: tanya dulu jika masih ada perubahan yang belum disimpan.
    fun mintaKembali() {
        if (adaYangBelumDisimpan) dialogBuang = true else onKembali()
    }
    BackHandler(enabled = adaYangBelumDisimpan) { dialogBuang = true }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                title = { Text("Edit Profil") },
                navigationIcon = {
                    IconButton(onClick = ::mintaKembali) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        val awal = state.awal
        if (awal == null) {
            // Foto profil lalu tiga kolom isian dan tombol simpan.
            LoadingState(Modifier.padding(innerPadding)) {
                SkeletonBox(Modifier.size(96.dp).align(Alignment.CenterHorizontally), CircleShape)
                repeat(3) { SkeletonKartu(56.dp) }
                SkeletonKartu(48.dp)
            }
            return@Scaffold
        }
        // Selama foto diunggah/dihapus, isian lain ikut dikunci.
        val aktif = !state.isLoading && !state.tersimpan && !state.mengunggahFoto

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BagianFoto(
                state = state,
                uid = awal.id,
                nama = state.nama.ifBlank { awal.nama },
                onKetukAvatar = { sheetFoto = true },
                onSimpanFoto = viewModel::simpanFoto,
                onBatalFoto = viewModel::batalFoto,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 16.dp),
            )

            KartuFormulir {
                FieldTeks(
                    nilai = state.nama,
                    onNilaiChange = viewModel::onNamaChange,
                    label = "Nama lengkap",
                    ikon = Icons.Outlined.Badge,
                    error = state.errorUntuk(FieldEdit.NAMA),
                    onSentuh = {},
                    enabled = aktif,
                )

                FieldUsername(state = state, onUsernameChange = viewModel::onUsernameChange, enabled = aktif)

                FieldTeks(
                    nilai = state.noHp,
                    onNilaiChange = viewModel::onNoHpChange,
                    label = "No. HP",
                    ikon = Icons.Outlined.Phone,
                    error = state.errorUntuk(FieldEdit.NO_HP),
                    onSentuh = {},
                    enabled = aktif,
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    placeholder = "08xxxxxxxxxx",
                )

                OutlinedTextField(
                    value = awal.email,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    supportingText = { Text("Email tidak dapat diubah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.simpan()
                },
                enabled = state.bisaSimpan,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Text("Simpan")
                }
            }
        }
    }

    if (sheetFoto) {
        SheetPilihFoto(
            punyaFoto = state.punyaFoto,
            bisaHapus = state.bisaHapusFoto,
            online = state.online,
            onTutup = { sheetFoto = false },
            onGaleri = {
                sheetFoto = false
                pilihGaleri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onKamera = {
                sheetFoto = false
                val adaIzin = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (adaIzin) bukaKamera() else mintaIzinKamera.launch(Manifest.permission.CAMERA)
            },
            onHapus = {
                sheetFoto = false
                dialogHapusFoto = true
            },
        )
    }

    if (dialogHapusFoto) {
        AlertDialog(
            onDismissRequest = { dialogHapusFoto = false },
            title = { Text("Hapus foto profil?") },
            text = { Text("Foto profil akan dihapus dan diganti dengan inisial nama.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogHapusFoto = false
                        viewModel.hapusFoto()
                    },
                    enabled = state.bisaHapusFoto,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { dialogHapusFoto = false }) { Text("Batal") } },
        )
    }

    if (dialogBuang) {
        AlertDialog(
            onDismissRequest = { dialogBuang = false },
            title = { Text("Buang perubahan?") },
            text = { Text("Perubahan yang belum disimpan akan hilang.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogBuang = false
                        onKembali()
                    },
                ) { Text("Buang") }
            },
            dismissButton = { TextButton(onClick = { dialogBuang = false }) { Text("Batal") } },
        )
    }
}

// Kolom username dengan status "sedang dicek", "tersedia", atau "sudah dipakai".
@Composable
private fun FieldUsername(state: EditProfilUiState, onUsernameChange: (String) -> Unit, enabled: Boolean) {
    val status = state.statusUsername
    val error = state.errorUntuk(FieldEdit.USERNAME) ?: when (status) {
        StatusUsername.Dipakai -> PESAN_USERNAME_DIPAKAI
        is StatusUsername.GagalCek -> status.pesan
        else -> null
    }
    FieldTeks(
        nilai = state.username,
        onNilaiChange = onUsernameChange,
        label = "Username",
        ikon = Icons.Outlined.AlternateEmail,
        error = error,
        onSentuh = {},
        enabled = enabled,
        keyboardType = KeyboardType.Ascii,
        visualTransformation = TampilHurufKecil,
        trailingIcon = when (status) {
            StatusUsername.Mengecek -> {
                { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
            }
            StatusUsername.Tersedia -> {
                { Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            }
            else -> null
        },
        pendukung = when (status) {
            StatusUsername.Mengecek -> "Mengecek ketersediaan…"
            StatusUsername.Tersedia -> "✓ Username tersedia"
            else -> "4–20 karakter: huruf kecil, angka, titik, underscore"
        },
        warnaPendukung = if (status == StatusUsername.Tersedia) MaterialTheme.colorScheme.primary else null,
    )
}

/**
 * Avatar besar (atau pratinjau foto yang belum disimpan) dengan ikon kamera kecil di pojok.
 * Selama foto diolah/diunggah: progress di atas avatar dan semua tombol foto nonaktif.
 */
@Composable
private fun BagianFoto(
    state: EditProfilUiState,
    uid: String,
    nama: String,
    onKetukAvatar: () -> Unit,
    onSimpanFoto: () -> Unit,
    onBatalFoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pratinjau = state.pratinjauFoto
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .clickable(enabled = state.bisaGantiFoto, role = Role.Button, onClick = onKetukAvatar)
                .semantics { contentDescription = "Ganti foto profil" },
        ) {
            if (pratinjau != null) {
                PratinjauFoto(pratinjau)
            } else {
                AvatarProfil(uid = uid, nama = nama, fotoVersi = state.fotoVersi, size = UKURAN_AVATAR, contentDescription = null)
            }
            if (state.sibukFoto) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                ) { CircularProgressIndicator(Modifier.size(36.dp)) }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (pratinjau != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onBatalFoto, enabled = !state.mengunggahFoto, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Batal")
                }
                Button(onClick = onSimpanFoto, enabled = state.bisaSimpanFoto, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Simpan Foto")
                }
            }
            if (!state.online) PesanButuhKoneksi(Modifier.padding(top = 8.dp))
        }
    }
}

/** JPEG hasil olahan (≤ 200 KB), di-decode di background. */
@Composable
private fun PratinjauFoto(jpeg: ByteArray) {
    val gambar by produceState<ImageBitmap?>(null, jpeg) {
        value = withContext(Dispatchers.Default) {
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.asImageBitmap()
        }
    }
    val g = gambar
    if (g != null) {
        Image(
            bitmap = g,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(UKURAN_AVATAR)
                .clip(CircleShape),
        )
    } else {
        SkeletonBox(Modifier.size(UKURAN_AVATAR), CircleShape)
    }
}

// Panel bawah untuk memilih sumber foto: galeri, kamera, atau hapus foto.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetPilihFoto(
    punyaFoto: Boolean,
    bisaHapus: Boolean,
    online: Boolean,
    onTutup: () -> Unit,
    onGaleri: () -> Unit,
    onKamera: () -> Unit,
    onHapus: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onTutup) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            Text(
                text = "Foto profil",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            BarisSheet(Icons.Outlined.PhotoLibrary, "Pilih dari Galeri", onClick = onGaleri)
            BarisSheet(Icons.Outlined.PhotoCamera, "Ambil Foto", onClick = onKamera)
            if (punyaFoto) {
                BarisSheet(
                    icon = Icons.Outlined.Delete,
                    judul = "Hapus Foto",
                    onClick = onHapus,
                    enabled = bisaHapus,
                    keterangan = if (!online) PESAN_BUTUH_KONEKSI else null,
                    warna = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

// Satu baris pilihan di panel foto.
@Composable
private fun BarisSheet(
    icon: ImageVector,
    judul: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    keterangan: String? = null,
    warna: Color = MaterialTheme.colorScheme.onSurface,
) {
    val warnaAktif = if (enabled) warna else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    ListItem(
        headlineContent = { Text(judul) },
        supportingContent = keterangan?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = warnaAktif,
            leadingIconColor = warnaAktif,
        ),
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    )
}
