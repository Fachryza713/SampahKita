package com.sampahkita.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sampahkita.app.ui.common.UiState

/** Tombol opsional di [EmptyState], mis. "Setor Sampah" saat riwayat masih kosong. */
@Immutable
data class TombolAksi(
    val label: String,
    val onClick: () -> Unit,
    val ikon: ImageVector? = null,
)

/**
 * Skeleton saat data dimuat. Isi [bentuk] dengan [SkeletonKartu], [SkeletonBaris], dsb. agar
 * menyerupai tata letak layar yang sebenarnya; bawaannya berupa daftar.
 */
@Composable
fun LoadingState(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    bentuk: @Composable ColumnScope.() -> Unit = { repeat(6) { SkeletonBaris() } },
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            // Pembaca layar cukup mendengar satu kalimat, bukan puluhan kotak kosong.
            .clearAndSetSemantics { contentDescription = "Memuat data" },
        content = bentuk,
    )
}

/** Data berhasil dimuat tetapi kosong. */
@Composable
fun EmptyState(
    ikon: ImageVector,
    judul: String,
    modifier: Modifier = Modifier,
    deskripsi: String? = null,
    tombolAksi: TombolAksi? = null,
) {
    StatusTengah(
        ikon = ikon,
        warnaLatarIkon = MaterialTheme.colorScheme.primaryContainer,
        warnaIkon = MaterialTheme.colorScheme.onPrimaryContainer,
        judul = judul,
        deskripsi = deskripsi,
        modifier = modifier,
    ) {
        if (tombolAksi != null) {
            Button(onClick = tombolAksi.onClick) {
                tombolAksi.ikon?.let {
                    Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(tombolAksi.label)
            }
        }
    }
}

/** Gagal memuat data; [pesan] dari `Throwable.toPesanIndonesia()`. */
@Composable
fun ErrorState(
    pesan: String,
    onCobaLagi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusTengah(
        ikon = Icons.Outlined.CloudOff,
        warnaLatarIkon = MaterialTheme.colorScheme.errorContainer,
        warnaIkon = MaterialTheme.colorScheme.onErrorContainer,
        judul = "Gagal memuat data",
        deskripsi = pesan,
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onCobaLagi) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Coba lagi")
        }
    }
}

/** Tampilkan isi layar sesuai [uiState]: skeleton, kosong, error + coba lagi, atau [konten]. */
@Composable
fun <T> KontenUiState(
    uiState: UiState<T>,
    onCobaLagi: () -> Unit,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = { LoadingState() },
    kosong: @Composable () -> Unit = { EmptyState(ikon = Icons.Outlined.Inbox, judul = "Belum ada data") },
    konten: @Composable (T) -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        when (uiState) {
            UiState.Loading -> loading()
            UiState.Empty -> kosong()
            is UiState.Error -> ErrorState(uiState.pesan, onCobaLagi)
            is UiState.Success -> konten(uiState.data)
        }
    }
}

/**
 * Ikon dalam lingkaran + judul + deskripsi + aksi, di tengah ruang yang tersedia.
 * Di dalam LazyColumn/scroll (tinggi tak terbatas) fillMaxSize tidak berpengaruh, jadi aman.
 */
@Composable
private fun StatusTengah(
    ikon: ImageVector,
    warnaLatarIkon: Color,
    warnaIkon: Color,
    judul: String,
    deskripsi: String?,
    modifier: Modifier = Modifier,
    aksi: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(warnaLatarIkon.copy(alpha = 0.4f))
                .padding(12.dp)
                .clip(CircleShape)
                .background(warnaLatarIkon),
        ) {
            Icon(ikon, contentDescription = null, tint = warnaIkon, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = judul,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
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
