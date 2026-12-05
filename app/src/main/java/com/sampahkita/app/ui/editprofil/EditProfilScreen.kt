package com.sampahkita.app.ui.editprofil

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonBox
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.profil.inisial
import com.sampahkita.app.ui.register.FieldTeks
import com.sampahkita.app.ui.register.StatusUsername
import com.sampahkita.app.ui.register.TampilHurufKecil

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
    val adaYangBelumDisimpan = state.adaPerubahan && !state.tersimpan

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }
    LaunchedEffect(state.tersimpan) {
        if (state.tersimpan) onTersimpan(PESAN_PROFIL_DIPERBARUI)
    }

    fun mintaKembali() {
        if (adaYangBelumDisimpan) dialogBuang = true else onKembali()
    }
    BackHandler(enabled = adaYangBelumDisimpan) { dialogBuang = true }

    Scaffold(
        topBar = {
            TopAppBar(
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
        val aktif = !state.isLoading && !state.tersimpan

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // TODO: foto profil
            AvatarInisial(
                nama = state.nama.ifBlank { awal.nama },
                uid = awal.id,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 16.dp),
            )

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

/** Lingkaran inisial nama; warna latar tetap per akun (dipilih dari hash uid). */
@Composable
private fun AvatarInisial(nama: String, uid: String, modifier: Modifier = Modifier) {
    val (latar, teks) = warnaAvatar(uid)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(latar),
    ) {
        Text(
            text = inisial(nama),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = teks,
        )
    }
}

/** Pasangan (latar, teks) dari colorScheme agar tetap kontras di tema terang & gelap. */
@Composable
private fun warnaAvatar(uid: String): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val pilihan = listOf(
        c.primary to c.onPrimary,
        c.secondary to c.onSecondary,
        c.tertiary to c.onTertiary,
        c.primaryContainer to c.onPrimaryContainer,
        c.secondaryContainer to c.onSecondaryContainer,
        c.tertiaryContainer to c.onTertiaryContainer,
    )
    return pilihan[Math.floorMod(uid.hashCode(), pilihan.size)]
}
