package com.sampahkita.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Tampilkan isi layar sesuai [uiState]: skeleton, kosong, error + coba lagi, atau [konten]. */
@Composable
fun <T> KontenUiState(
    uiState: UiState<T>,
    onCobaLagi: () -> Unit,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = { SkeletonDaftar() },
    kosong: @Composable () -> Unit = { PesanKosong(judul = "Belum ada data") },
    konten: @Composable (T) -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        when (uiState) {
            UiState.Loading -> loading()
            UiState.Empty -> kosong()
            is UiState.Error -> PesanError(uiState.pesan, onCobaLagi)
            is UiState.Success -> konten(uiState.data)
        }
    }
}

@Composable
fun SkeletonDaftar(modifier: Modifier = Modifier, jumlah: Int = 4) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(jumlah) { SkeletonBox(Modifier.fillMaxWidth().height(64.dp)) }
    }
}

@Composable
fun PesanKosong(
    judul: String,
    modifier: Modifier = Modifier,
    deskripsi: String? = null,
    ikon: ImageVector = Icons.Outlined.Inbox,
) {
    PesanTengah(ikon, judul, deskripsi, modifier)
}

@Composable
fun PesanError(pesan: String, onCobaLagi: () -> Unit, modifier: Modifier = Modifier) {
    PesanTengah(Icons.Outlined.CloudOff, "Gagal memuat data", pesan, modifier) {
        OutlinedButton(onClick = onCobaLagi) { Text("Coba lagi") }
    }
}

@Composable
private fun PesanTengah(
    ikon: ImageVector,
    judul: String,
    deskripsi: String?,
    modifier: Modifier = Modifier,
    aksi: @Composable () -> Unit = {},
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
    ) {
        Icon(ikon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(judul, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (deskripsi != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = deskripsi,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        aksi()
    }
}
