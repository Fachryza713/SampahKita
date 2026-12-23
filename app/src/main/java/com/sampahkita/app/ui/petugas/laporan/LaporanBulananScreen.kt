package com.sampahkita.app.ui.petugas.laporan

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatBulan
import com.sampahkita.app.ui.common.formatKg
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.SkeletonTeks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaporanBulananScreen(
    onBack: () -> Unit,
    viewModel: LaporanBulananViewModel = viewModel(factory = LaporanBulananViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bulanDipilih by viewModel.bulanDipilih.collectAsStateWithLifecycle()
    val bisaBerikutnya by viewModel.bisaBulanBerikutnya.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tampilkanPratinjau by remember { mutableStateOf(false) }

    val buatDokumenCsv = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val laporan = uiState.dataOrNull() ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val hasil = runCatching {
                val csv = formatCsvLaporanBulanan(laporan)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Gagal membuka file tujuan")
                }
            }
            val pesan = if (hasil.isSuccess) "CSV laporan bulanan disimpan" else "Gagal menyimpan CSV"
            snackbarHostState.showSnackbar(pesan)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Laporan Bulanan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                LoadingState {
                    SkeletonKartu(56.dp)
                    SkeletonKartu(140.dp)
                    SkeletonTeks(Modifier.fillMaxWidth(0.5f))
                    repeat(4) { SkeletonBaris() }
                }
            },
        ) { laporan ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(contentType = "pemilih_bulan") {
                    PemilihBulanCard(
                        bulan = bulanDipilih,
                        bisaBerikutnya = bisaBerikutnya,
                        onSebelumnya = viewModel::bulanSebelumnya,
                        onBerikutnya = viewModel::bulanBerikutnya,
                    )
                }
                item(contentType = "ringkasan") {
                    RingkasanLaporanCard(laporan)
                }
                item(contentType = "aksi") {
                    AksiPengumumanSection(
                        onPratinjau = { tampilkanPratinjau = true },
                        onSalin = {
                            salinKeClipboard(context, formatPengumumanBulanan(laporan))
                            scope.launch { snackbarHostState.showSnackbar("Teks pengumuman disalin") }
                        },
                        onEksporCsv = {
                            buatDokumenCsv.launch("laporan-sampahkita-${laporan.bulan}.csv")
                        },
                    )
                }
                item(contentType = "judul_kategori") {
                    Text(
                        text = "Harga & rekap per jenis sampah",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                item(contentType = "kartu_kategori") {
                    RekapKategoriCard(laporan.perKategori)
                }
                item(contentType = "judul_warga") {
                    Text(
                        text = "Rekap per warga (${laporan.totalWarga} warga)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                itemsIndexed(
                    items = laporan.perWarga,
                    key = { _, item -> item.userId },
                    contentType = { _, _ -> "warga" },
                ) { idx, warga ->
                    RekapWargaCard(nomor = idx + 1, warga = warga)
                }
            }

            if (tampilkanPratinjau) {
                val teksPengumuman = remember(laporan) { formatPengumumanBulanan(laporan) }
                DialogPratinjauPengumuman(
                    teks = teksPengumuman,
                    onSalin = {
                        salinKeClipboard(context, teksPengumuman)
                        tampilkanPratinjau = false
                        scope.launch { snackbarHostState.showSnackbar("Teks pengumuman disalin") }
                    },
                    onBagikan = {
                        bagikanTeks(context, "Laporan Bulanan ${laporan.namaUnit}", teksPengumuman)
                    },
                    onTutup = { tampilkanPratinjau = false },
                )
            }
        }
    }
}

@Composable
private fun PemilihBulanCard(
    bulan: YearMonth,
    bisaBerikutnya: Boolean,
    onSebelumnya: () -> Unit,
    onBerikutnya: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onSebelumnya) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "Bulan sebelumnya")
            }
            Text(
                text = formatBulan(bulan),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = onBerikutnya, enabled = bisaBerikutnya) {
                Icon(Icons.Outlined.ChevronRight, contentDescription = "Bulan berikutnya")
            }
        }
    }
}

@Composable
private fun RingkasanLaporanCard(laporan: LaporanBulanan) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(laporan.namaUnit, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            Row {
                StatItem("Setoran", "${laporan.jumlahSetoran}x", Modifier.weight(1f))
                StatItem("Total berat", formatKg(laporan.totalKg), Modifier.weight(1f))
                StatItem("Nilai setor", formatRupiah(laporan.totalSetor), Modifier.weight(1.3f))
            }
            Spacer(Modifier.height(12.dp))
            Row {
                StatItem("Warga aktif", "${laporan.jumlahWargaAktif}/${laporan.totalWarga}", Modifier.weight(1f))
                StatItem("Pencairan", formatRupiah(laporan.totalPencairan), Modifier.weight(1f))
                StatItem("Total saldo", formatRupiah(laporan.totalSaldoWarga), Modifier.weight(1.3f))
            }
        }
    }
}

@Composable
private fun StatItem(label: String, nilai: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = nilai,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AksiPengumumanSection(
    onPratinjau: () -> Unit,
    onSalin: () -> Unit,
    onEksporCsv: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onPratinjau,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pratinjau & Umumkan")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onSalin, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin teks")
            }
            OutlinedButton(onClick = onEksporCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ekspor CSV")
            }
        }
    }
}

@Composable
private fun RekapKategoriCard(daftar: List<RekapKategori>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            daftar.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.nama, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${formatRupiah(item.hargaPerKg)}/kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatKg(item.totalKg),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = formatRupiah(item.totalRupiah),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RekapWargaCard(nomor: Int, warga: RekapWarga) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$nomor.",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = warga.nama,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val ringkas = buildString {
                    if (warga.jumlahSetoran > 0) {
                        append("${warga.jumlahSetoran}x setor · ${formatKg(warga.totalKgBulan)}")
                    } else {
                        append("Belum setor bulan ini")
                    }
                    if (warga.totalPencairanBulan > 0) {
                        append(" · Cair ${formatRupiah(warga.totalPencairanBulan)}")
                    }
                }
                Text(
                    text = ringkas,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatRupiah(warga.saldoSaatIni),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (warga.totalSetorBulan > 0) {
                    Text(
                        text = "+${formatRupiah(warga.totalSetorBulan)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogPratinjauPengumuman(
    teks: String,
    onSalin: () -> Unit,
    onBagikan: () -> Unit,
    onTutup: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Siap Diumumkan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = teks,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        },
        confirmButton = {
            Button(onClick = onBagikan) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onTutup) { Text("Tutup") }
                TextButton(onClick = onSalin) { Text("Salin") }
            }
        },
    )
}

private fun salinKeClipboard(context: Context, teks: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Laporan Bulanan SampahKita", teks))
}

private fun bagikanTeks(context: Context, subjek: String, teks: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subjek)
        putExtra(Intent.EXTRA_TEXT, teks)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan laporan bulanan"))
}
