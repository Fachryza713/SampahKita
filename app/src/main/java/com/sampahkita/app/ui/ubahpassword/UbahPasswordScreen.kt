package com.sampahkita.app.ui.ubahpassword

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.R
import com.sampahkita.app.ui.components.KartuFormulir
import com.sampahkita.app.ui.register.FieldTeks
import com.sampahkita.app.ui.register.IndikatorKekuatan
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

// Halaman Ubah Password: password lama, password baru, dan konfirmasi.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UbahPasswordScreen(
    onKembali: () -> Unit,
    /** Dipanggil sekali setelah berhasil, dengan pesan untuk Snackbar di layar sebelumnya. */
    onBerhasil: (pesan: String) -> Unit,
    viewModel: UbahPasswordViewModel = viewModel(factory = UbahPasswordViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val aktif = !state.isLoading && !state.tersimpan

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }
    LaunchedEffect(state.tersimpan) {
        if (state.tersimpan) onBerhasil(PESAN_PASSWORD_DIUBAH)
    }

    // Kolom password dengan ikon mata; dipakai untuk ketiga kolom.
    @Composable
    fun FieldPasswordDenganMata(
        field: FieldPassword,
        nilai: String,
        onNilaiChange: (String) -> Unit,
        label: String,
        ikon: ImageVector,
        imeAction: ImeAction = ImeAction.Next,
        pendukung: String? = null,
    ) {
        val terlihat = field in state.terlihat
        FieldTeks(
            nilai = nilai,
            onNilaiChange = onNilaiChange,
            label = label,
            ikon = ikon,
            error = state.errorUntuk(field),
            onSentuh = { viewModel.sentuh(field) },
            enabled = aktif,
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
            keyboardActions = if (imeAction == ImeAction.Done) {
                KeyboardActions(onDone = { focusManager.clearFocus() })
            } else {
                KeyboardActions.Default
            },
            visualTransformation = if (terlihat) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                // Tidak ikut urutan fokus keyboard, agar "Next" langsung ke field berikutnya.
                IconButton(
                    onClick = { viewModel.toggleTerlihat(field) },
                    modifier = Modifier.focusProperties { canFocus = false },
                ) {
                    Icon(
                        imageVector = if (terlihat) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (terlihat) "Sembunyikan $label" else "Tampilkan $label",
                    )
                }
            },
            pendukung = pendukung,
        )
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                title = { Text("Ubah Password") },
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
            if (state.dikelolaGoogle) {
                InfoPasswordGoogle()
            } else {
                Text(
                    text = "Masukkan password lama untuk memastikan ini memang kamu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )

                KartuFormulir {
                    FieldPasswordDenganMata(
                        field = FieldPassword.LAMA,
                        nilai = state.passwordLama,
                        onNilaiChange = viewModel::onPasswordLamaChange,
                        label = "Password lama",
                        ikon = Icons.Outlined.Key,
                    )

                    FieldPasswordDenganMata(
                        field = FieldPassword.BARU,
                        nilai = state.passwordBaru,
                        onNilaiChange = viewModel::onPasswordBaruChange,
                        label = "Password baru",
                        ikon = Icons.Outlined.Lock,
                        pendukung = "Minimal 8 karakter, berisi huruf dan angka",
                    )
                    if (state.passwordBaru.isNotEmpty()) {
                        IndikatorKekuatan(state.kekuatan)
                    }

                    FieldPasswordDenganMata(
                        field = FieldPassword.KONFIRMASI,
                        nilai = state.konfirmasi,
                        onNilaiChange = viewModel::onKonfirmasiChange,
                        label = "Konfirmasi password baru",
                        ikon = Icons.Outlined.LockReset,
                        imeAction = ImeAction.Done,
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
                        Text("Ubah Password")
                    }
                }
            }
        }
    }
}

/** Pengganti form untuk akun yang hanya masuk dengan Google. */
@Composable
private fun InfoPasswordGoogle() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_google),
                contentDescription = null,
                tint = Color.Unspecified, // logo merek tetap berwarna asli
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = "Akun ini masuk dengan Google. Password dikelola oleh Google.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
