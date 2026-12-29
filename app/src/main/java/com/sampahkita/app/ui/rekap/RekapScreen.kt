package com.sampahkita.app.ui.rekap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.ErrorState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonKartu

/** Nasabah: rekap setoran sendiri di semua Bank Sampah. */
@Composable
fun RekapScreen(
    onKembali: () -> Unit,
    viewModel: RekapViewModel = viewModel(factory = RekapViewModel.factory(Role.NASABAH)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    KerangkaRekap(Screen.Rekap.judul, state, viewModel, onKembali) { isi ->
        item(contentType = "ringkasan") {
            RingkasanRekap(
                "Setoran" to "${isi.rekap.jumlahSetoran} kali",
                "Total diterima" to formatRupiah(isi.rekap.totalRupiah),
            )
        }
        item(contentType = "grafik") {
            GrafikRekap(isi.rekap, isi.kategori, kunci = state.pilihan.aktif.toString())
        }
    }
}

/** Pemilih periode di paling atas, lalu [konten], skeleton, kosong, atau error. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KerangkaRekap(
    judul: String,
    state: RekapUiState,
    viewModel: RekapViewModel,
    onKembali: () -> Unit,
    konten: LazyListScope.(IsiRekap) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(judul) },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "periode", contentType = "periode") {
                PemilihPeriode(state.pilihan, state.hariIni, viewModel)
            }
            when (val isi = state.isi) {
                UiState.Loading -> item(contentType = "status") {
                    // Ringkasan, donat dengan legenda, lalu kartu minyak.
                    LoadingState(contentPadding = PaddingValues(0.dp)) {
                        SkeletonKartu(88.dp)
                        SkeletonKartu(220.dp)
                        SkeletonKartu(60.dp)
                    }
                }
                UiState.Empty -> item(contentType = "status") {
                    EmptyState(ikon = Icons.Outlined.Recycling, judul = "Belum ada setoran di periode ini")
                }
                is UiState.Error -> item(contentType = "status") { ErrorState(isi.pesan, viewModel::cobaLagi) }
                is UiState.Success -> konten(isi.data)
            }
        }
    }
}

/** Angka utama periode ini: dua angka per baris agar nominal besar tetap muat. */
@Composable
fun RingkasanRekap(vararg angka: Pair<String, String>, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            angka.toList().chunked(2).forEach { baris ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    baris.forEach { (label, nilai) ->
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            Text(label, style = MaterialTheme.typography.bodySmall)
                            Text(nilai, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Pintu masuk ke rekap dari kartu ringkasan; warnanya mengikuti teks kartu. */
@Composable
fun TombolLihatRekap(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
        modifier = modifier,
    ) { Text("Lihat rekap") }
}
