package com.sampahkita.app.ui.petugas.validasi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggal
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.MuatLagiSaatDekatAkhir
import com.sampahkita.app.ui.components.PesanButuhKoneksi
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.SkeletonTeks
import com.sampahkita.app.ui.components.TIPE_MUAT_LAGI
import com.sampahkita.app.ui.petugas.PengajuanItem
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

// Halaman Validasi: petugas menyetujui atau menolak pencairan saldo.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidasiPencairanScreen(viewModel: ValidasiPencairanViewModel = viewModel(factory = ValidasiPencairanViewModel.Factory)) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.pesan.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Validasi Pencairan") }, colors = warnaBarAtas()) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                LoadingState {
                    SkeletonTeks(Modifier.fillMaxWidth(0.4f))
                    repeat(3) { SkeletonKartu(132.dp) }
                }
            },
            kosong = {
                EmptyState(
                    ikon = Icons.Outlined.TaskAlt,
                    judul = "Semua pengajuan sudah divalidasi",
                    deskripsi = "Pengajuan pencairan baru dari nasabah akan muncul di sini.",
                )
            },
        ) { state ->
            val listState = rememberLazyListState()
            MuatLagiSaatDekatAkhir(listState, state.bisaMuatLagi, viewModel::muatLagi)

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(contentType = "ringkasan") {
                    Text(
                        // Daftar dimuat per halaman: "50+" selama masih ada halaman berikutnya.
                        text = "${state.pengajuan.size}${if (state.bisaMuatLagi) "+" else ""} pengajuan menunggu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!state.online) PesanButuhKoneksi(Modifier.padding(top = 4.dp))
                }
                items(state.pengajuan, key = { it.transaksi.id }, contentType = { "pengajuan" }) { item ->
                    PengajuanCard(
                        item = item,
                        sedangDiproses = state.diproses == item.transaksi.id,
                        terkunci = state.diproses != null || !state.online,
                        onSetujui = { viewModel.setujui(item) },
                        onTolak = { viewModel.mulaiTolak(item) },
                    )
                }
                if (state.bisaMuatLagi) {
                    // Halaman berikutnya sedang dimuat: kartu skeleton, bukan spinner.
                    item(key = "muatLagi", contentType = TIPE_MUAT_LAGI) { SkeletonKartu(132.dp) }
                }
            }
        }
    }

    // Layar ini hanya ikut rekomposisi saat dialog dibuka/ditutup atau isinya berubah.
    val stateDialog by remember { derivedStateOf { uiState.dataOrNull()?.takeIf { it.ditolak != null } } }
    val state = stateDialog ?: return
    state.ditolak?.let { item ->
        AlertDialog(
            onDismissRequest = viewModel::batalTolak,
            title = { Text("Tolak pengajuan?") },
            text = {
                Column {
                    Text("${item.namaNasabah} · ${formatRupiah(item.transaksi.nominal)}")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.alasan,
                        onValueChange = viewModel::onAlasanChange,
                        label = { Text("Alasan penolakan (wajib)") },
                        placeholder = { Text("mis. Kas unit sedang kosong") },
                        isError = state.alasan.isBlank(),
                        minLines = 2,
                    )
                    if (!state.online) PesanButuhKoneksi(Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::konfirmasiTolak,
                    enabled = state.alasan.isNotBlank() && state.online,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Tolak") }
            },
            dismissButton = { TextButton(onClick = viewModel::batalTolak) { Text("Batal") } },
        )
    }
}

// Satu pengajuan dengan tombol Tolak dan Setujui.
@Composable
private fun PengajuanCard(
    item: PengajuanItem,
    sedangDiproses: Boolean,
    terkunci: Boolean,
    onSetujui: () -> Unit,
    onTolak: () -> Unit,
) {
    Kartu {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.namaNasabah,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatTanggal(item.transaksi.tanggal),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Ambil di ${item.namaBank}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = formatRupiah(item.transaksi.nominal),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTolak,
                    enabled = !terkunci,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tolak")
                }
                Button(onClick = onSetujui, enabled = !terkunci, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (sedangDiproses) "Memproses…" else "Setujui")
                }
            }
        }
    }
}
