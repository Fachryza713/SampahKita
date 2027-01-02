package com.sampahkita.app.ui.register

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.User
import com.sampahkita.app.ui.components.KartuFormulir
import com.sampahkita.app.ui.login.TombolGoogle
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

// Halaman Daftar: buat akun nasabah dengan email atau Google.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onKembali: () -> Unit,
    onDaftarBerhasil: (User) -> Unit,
    /** Daftar dengan Google memakai akun Google baru. */
    onPerluLengkapiProfil: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val activity = LocalActivity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val aktif = state.aktif
    val transformasiPassword =
        if (state.passwordTerlihat) VisualTransformation.None else PasswordVisualTransformation()

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }
    LaunchedEffect(state.hasilGoogle) {
        when (val hasil = state.hasilGoogle) {
            // Email Google yang sudah terdaftar: langsung masuk, tanpa dialog pendaftaran.
            is HasilGoogle.SudahPunyaProfil -> onDaftarBerhasil(hasil.user)
            is HasilGoogle.PerluLengkapiProfil -> onPerluLengkapiProfil()
            null -> Unit
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                title = { Text("Daftar Akun") },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Buat akun nasabah untuk mulai menabung dari sampah.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            TombolGoogle(
                teks = "Daftar dengan Google",
                onClick = {
                    focusManager.clearFocus()
                    activity?.let(viewModel::daftarDenganGoogle)
                },
                memuat = state.sedangGoogle,
                enabled = aktif,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 12.dp),
            ) {
                HorizontalDivider(Modifier.weight(1f))
                Text(
                    text = "atau daftar dengan email",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(Modifier.weight(1f))
            }

            KartuFormulir {
                FieldTeks(
                    nilai = state.nama,
                    onNilaiChange = viewModel::onNamaChange,
                    label = "Nama lengkap",
                    ikon = Icons.Outlined.Badge,
                    error = state.errorUntuk(FieldDaftar.NAMA),
                    onSentuh = { viewModel.sentuh(FieldDaftar.NAMA) },
                    enabled = aktif,
                )

                FieldUsername(
                    nilai = state.username,
                    status = state.statusUsername,
                    errorValidasi = state.errorUntuk(FieldDaftar.USERNAME),
                    onNilaiChange = viewModel::onUsernameChange,
                    onSentuh = { viewModel.sentuh(FieldDaftar.USERNAME) },
                    enabled = aktif,
                )

                FieldTeks(
                    nilai = state.email,
                    onNilaiChange = viewModel::onEmailChange,
                    label = "Email",
                    ikon = Icons.Outlined.Email,
                    error = state.errorUntuk(FieldDaftar.EMAIL),
                    onSentuh = { viewModel.sentuh(FieldDaftar.EMAIL) },
                    enabled = aktif,
                    keyboardType = KeyboardType.Email,
                )

                FieldTeks(
                    nilai = state.noHp,
                    onNilaiChange = viewModel::onNoHpChange,
                    label = "No. HP",
                    ikon = Icons.Outlined.Phone,
                    error = state.errorUntuk(FieldDaftar.NO_HP),
                    onSentuh = { viewModel.sentuh(FieldDaftar.NO_HP) },
                    enabled = aktif,
                    keyboardType = KeyboardType.Phone,
                    placeholder = "08xxxxxxxxxx",
                )

                FieldTeks(
                    nilai = state.password,
                    onNilaiChange = viewModel::onPasswordChange,
                    label = "Password",
                    ikon = Icons.Outlined.Lock,
                    error = state.errorUntuk(FieldDaftar.PASSWORD),
                    onSentuh = { viewModel.sentuh(FieldDaftar.PASSWORD) },
                    enabled = aktif,
                    keyboardType = KeyboardType.Password,
                    visualTransformation = transformasiPassword,
                    trailingIcon = {
                        // Tidak ikut urutan fokus keyboard, agar "Next" langsung ke Konfirmasi password.
                        IconButton(
                            onClick = viewModel::togglePasswordTerlihat,
                            modifier = Modifier.focusProperties { canFocus = false },
                        ) {
                            Icon(
                                imageVector = if (state.passwordTerlihat) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (state.passwordTerlihat) "Sembunyikan password" else "Tampilkan password",
                            )
                        }
                    },
                    pendukung = "Minimal 8 karakter, berisi huruf dan angka",
                )
                if (state.password.isNotEmpty()) {
                    IndikatorKekuatan(state.kekuatan)
                }

                FieldTeks(
                    nilai = state.konfirmasi,
                    onNilaiChange = viewModel::onKonfirmasiChange,
                    label = "Konfirmasi password",
                    ikon = Icons.Outlined.LockReset,
                    error = state.errorUntuk(FieldDaftar.KONFIRMASI),
                    onSentuh = { viewModel.sentuh(FieldDaftar.KONFIRMASI) },
                    enabled = aktif,
                    keyboardType = KeyboardType.Password,
                    visualTransformation = transformasiPassword,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = state.setuju,
                        enabled = aktif,
                        role = Role.Checkbox,
                        onValueChange = viewModel::onSetujuChange,
                    )
                    .padding(vertical = 4.dp),
            ) {
                Checkbox(checked = state.setuju, onCheckedChange = null, enabled = aktif)
                Spacer(Modifier.width(12.dp))
                Text("Saya setuju dengan syarat & ketentuan", style = MaterialTheme.typography.bodyMedium)
            }

            state.error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.daftar()
                },
                enabled = state.bisaDaftar,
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
                    Text("Daftar")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Sudah punya akun?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onKembali, enabled = aktif) { Text("Masuk") }
            }
        }
    }

    state.berhasil?.let { user ->
        AlertDialog(
            onDismissRequest = {}, // harus lewat tombol agar langsung masuk ke Beranda
            icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
            title = { Text("Pendaftaran berhasil") },
            text = { Text("Akun berhasil dibuat. Cek email untuk verifikasi.") },
            confirmButton = { TextButton(onClick = { onDaftarBerhasil(user) }) { Text("Lanjut") } },
        )
    }
}

/** Field username dengan status cek ketersediaan; dipakai Daftar dan Lengkapi Profil. */
@Composable
internal fun FieldUsername(
    nilai: String,
    status: StatusUsername,
    /** Error validasi format (sudah memperhitungkan "disentuh"). */
    errorValidasi: String?,
    onNilaiChange: (String) -> Unit,
    onSentuh: () -> Unit,
    enabled: Boolean,
) {
    val error = errorValidasi ?: when (status) {
        StatusUsername.Dipakai -> PESAN_USERNAME_DIPAKAI
        is StatusUsername.GagalCek -> status.pesan
        else -> null
    }
    FieldTeks(
        nilai = nilai,
        onNilaiChange = onNilaiChange,
        label = "Username",
        ikon = Icons.Outlined.AlternateEmail,
        error = error,
        onSentuh = onSentuh,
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

/** Username selalu tampil huruf kecil tanpa mengubah teks yang sedang diketik. */
internal val TampilHurufKecil = VisualTransformation { teks ->
    TransformedText(AnnotatedString(keHurufKecil(teks.text)), OffsetMapping.Identity)
}

// Batang kekuatan password: lemah, sedang, atau kuat.
@Composable
internal fun IndikatorKekuatan(kekuatan: KekuatanPassword) {
    val (progres, warna) = when (kekuatan) {
        KekuatanPassword.LEMAH -> 1 / 3f to MaterialTheme.colorScheme.error
        KekuatanPassword.SEDANG -> 2 / 3f to MaterialTheme.colorScheme.tertiary
        KekuatanPassword.KUAT -> 1f to MaterialTheme.colorScheme.primary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, bottom = 4.dp),
    ) {
        LinearProgressIndicator(
            progress = { progres },
            color = warna,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Kekuatan: ${kekuatan.label}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * OutlinedTextField yang memanggil [onSentuh] saat kehilangan fokus setelah pernah difokuskan,
 * supaya error tidak tampil saat halaman baru dibuka.
 */
@Composable
internal fun FieldTeks(
    nilai: String,
    onNilaiChange: (String) -> Unit,
    label: String,
    ikon: ImageVector,
    error: String?,
    onSentuh: () -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    placeholder: String? = null,
    /** Teks bantuan saat tidak ada error. */
    pendukung: String? = null,
    warnaPendukung: Color? = null,
) {
    var pernahFokus by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = nilai,
        onValueChange = onNilaiChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = { Icon(ikon, contentDescription = null) },
        trailingIcon = trailingIcon,
        isError = error != null,
        supportingText = when {
            error != null -> { { Text(error) } }
            pendukung != null -> { { Text(pendukung, color = warnaPendukung ?: LocalContentColor.current) } }
            else -> null
        },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { fokus ->
                if (fokus.isFocused) {
                    pernahFokus = true
                } else if (pernahFokus) {
                    onSentuh()
                }
            },
    )
}
