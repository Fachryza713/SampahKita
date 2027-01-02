package com.sampahkita.app.ui.lupapassword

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
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KartuFormulir
import com.sampahkita.app.ui.register.FieldTeks
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

// Halaman Lupa Password: kirim link reset ke email pengguna.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LupaPasswordScreen(
    onKembali: () -> Unit,
    viewModel: LupaPasswordViewModel = viewModel(factory = LupaPasswordViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    // Tutup keyboard lalu kirim link.
    fun kirim() {
        focusManager.clearFocus()
        viewModel.kirim()
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                title = { Text("Lupa Password") },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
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
                text = "Masukkan email atau username akunmu. Kami akan mengirim link untuk membuat password baru.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            KartuFormulir {
                FieldTeks(
                    nilai = state.identifier,
                    onNilaiChange = viewModel::onIdentifierChange,
                    label = "Email atau username",
                    ikon = Icons.Outlined.Person,
                    error = state.errorTampil() ?: state.error,
                    onSentuh = viewModel::sentuh,
                    enabled = !state.isLoading,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Send,
                    keyboardActions = KeyboardActions(onSend = { kirim() }),
                )
            }

            if (state.terkirim) {
                Kartu(
                    warna = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Outlined.MarkEmailRead, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(PESAN_LINK_TERKIRIM, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = ::kirim,
                enabled = state.bisaKirim,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                when {
                    state.isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                    state.sisaDetik > 0 -> Text("Kirim ulang dalam ${state.sisaDetik} detik")
                    state.terkirim -> Text("Kirim Ulang")
                    else -> Text("Kirim Link Reset")
                }
            }
        }
    }
}
