package com.sampahkita.app.ui.lengkapiprofil

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.R
import com.sampahkita.app.data.model.User
import com.sampahkita.app.ui.components.KartuFormulir
import com.sampahkita.app.ui.register.FieldDaftar
import com.sampahkita.app.ui.register.FieldTeks
import com.sampahkita.app.ui.register.FieldUsername
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

/**
 * Akun Google baru: isi nama, username, dan No. HP sebelum masuk penuh. Tidak ada password
 * (dikelola Google). Tombol back sistem dan "Batal" meminta konfirmasi lalu logout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LengkapiProfilScreen(
    /** Profil tersimpan → beranda (back stack dibersihkan). */
    onTersimpan: (User) -> Unit,
    /** Sudah logout → Login. */
    onKeluar: () -> Unit,
    viewModel: LengkapiProfilViewModel = viewModel(factory = LengkapiProfilViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val aktif = !state.sibuk

    LaunchedEffect(state.tersimpan) {
        state.tersimpan?.let(onTersimpan)
    }
    LaunchedEffect(state.keluar) {
        if (state.keluar) onKeluar()
    }
    // Halaman ini akar back stack: tanpa ini tombol back menutup aplikasi.
    BackHandler { viewModel.mintaBatal() }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Lengkapi Profil") }, colors = warnaBarAtas()) },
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
                text = "Satu langkah lagi sebelum mulai menabung sampah.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            KartuFormulir {
                OutlinedTextField(
                    value = state.email,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Email Google") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_google),
                            contentDescription = null,
                            tint = Color.Unspecified, // logo merek tetap berwarna asli
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    supportingText = { Text("Dari akun Google, tidak bisa diubah") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        // Hanya tampilan: lewati saat berpindah field dengan keyboard.
                        .focusProperties { canFocus = false },
                )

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
                    nilai = state.noHp,
                    onNilaiChange = viewModel::onNoHpChange,
                    label = "No. HP",
                    ikon = Icons.Outlined.Phone,
                    error = state.errorUntuk(FieldDaftar.NO_HP),
                    onSentuh = { viewModel.sentuh(FieldDaftar.NO_HP) },
                    enabled = aktif,
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    placeholder = "08xxxxxxxxxx",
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
                    Text("Simpan & Mulai")
                }
            }
            TextButton(
                onClick = viewModel::mintaBatal,
                enabled = aktif,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                if (state.sedangKeluar) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Text("Batal, pakai akun lain")
                }
            }
        }
    }

    if (state.tampilDialogBatal) {
        AlertDialog(
            onDismissRequest = viewModel::tutupDialogBatal,
            title = { Text("Batalkan pendaftaran?") },
            text = { Text("Profil belum disimpan. Kamu akan keluar dan bisa memilih akun Google lain.") },
            confirmButton = { TextButton(onClick = viewModel::konfirmasiBatal) { Text("Keluar") } },
            dismissButton = { TextButton(onClick = viewModel::tutupDialogBatal) { Text("Lanjut isi") } },
        )
    }
}
