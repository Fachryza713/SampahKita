package com.sampahkita.app.ui.tabungan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.repository.nilaiItem
import com.sampahkita.app.ui.common.LocaleIndonesia
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatJumlah
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggal
import com.sampahkita.app.ui.common.formatTotal
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.IkonWadah
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KartuUtama
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.MuatLagiSaatDekatAkhir
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.SkeletonTeks
import com.sampahkita.app.ui.components.TIPE_MUAT_LAGI
import com.sampahkita.app.ui.components.TombolAksi
import com.sampahkita.app.ui.rekap.TombolLihatRekap
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// Judul kelompok bulan, mis. "November 2026".
private val formatBulan = DateTimeFormatter.ofPattern("MMMM yyyy", LocaleIndonesia)

// Halaman Buku Tabungan: saldo, tiket menunggu, filter, dan riwayat per bulan.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabunganScreen(
    /** Buka Drop-Off Pass (QR) tiket yang masih menunggu dipindai. */
    onBukaTiket: (tiketId: String) -> Unit,
    onSetorSampah: () -> Unit,
    onLihatRekap: () -> Unit,
    viewModel: TabunganViewModel = viewModel(factory = TabunganViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Buku Tabungan") }, colors = warnaBarAtas()) },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                // Ringkasan, tab filter, lalu riwayat per bulan.
                LoadingState {
                    SkeletonKartu(184.dp)
                    SkeletonKartu(48.dp)
                    SkeletonTeks(Modifier.fillMaxWidth(0.3f))
                    repeat(5) { SkeletonBaris() }
                }
            },
        ) { state ->
            Column(Modifier.fillMaxSize()) {
                Ringkasan(state, onLihatRekap, Modifier.padding(horizontal = 16.dp))
                if (state.tiketMenunggu.isNotEmpty()) {
                    TiketMenunggu(
                        tiket = state.tiketMenunggu,
                        namaBank = { id -> state.bankById(id)?.nama ?: "Bank Sampah" },
                        onBuka = onBukaTiket,
                        modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                PrimaryTabRow(selectedTabIndex = state.filter.ordinal, containerColor = Color.Transparent) {
                    FilterTabungan.entries.forEach { f ->
                        Tab(
                            selected = state.filter == f,
                            onClick = { viewModel.pilihFilter(f) },
                            text = { Text(f.label) },
                        )
                    }
                }
                val kelompok = state.kelompok
                if (kelompok.isEmpty()) {
                    EmptyState(
                        ikon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        judul = "Belum ada transaksi",
                        deskripsi = "Yuk setor sampah pertamamu!",
                        tombolAksi = TombolAksi("Setor Sampah", onSetorSampah, IkonSampahKita.Setor),
                    )
                } else {
                    DaftarTransaksi(
                        kelompok = kelompok,
                        bisaMuatLagi = state.bisaMuatLagi,
                        onMuatLagi = viewModel::muatLagi,
                        onPilih = viewModel::pilihTransaksi,
                    )
                }
            }
        }
    }

    // Layar ini hanya ikut rekomposisi saat detail dibuka/ditutup, bukan setiap uiState berubah.
    val stateDetail by remember { derivedStateOf { uiState.dataOrNull()?.takeIf { it.terpilih != null } } }
    stateDetail?.let { state ->
        state.terpilih?.let { t ->
            ModalBottomSheet(
                onDismissRequest = { viewModel.pilihTransaksi(null) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                DetailTransaksi(t, state)
            }
        }
    }
}

/** Daftar per bulan; memuat transaksi berikutnya saat di-scroll mendekati akhir. */
@Composable
private fun DaftarTransaksi(
    kelompok: List<KelompokBulan>,
    bisaMuatLagi: Boolean,
    onMuatLagi: () -> Unit,
    onPilih: (Transaksi) -> Unit,
) {
    val listState = rememberLazyListState()
    MuatLagiSaatDekatAkhir(listState, bisaMuatLagi, onMuatLagi)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        kelompok.forEach { grup ->
            item(key = grup.bulan.toString(), contentType = "bulan") { HeaderBulan(grup.bulan) }
            items(grup.transaksi, key = { it.id }, contentType = { "transaksi" }) { t ->
                TransaksiRow(t, onClick = { onPilih(t) })
            }
        }
        if (bisaMuatLagi) {
            // Halaman berikutnya sedang dimuat: baris skeleton, bukan spinner.
            item(key = "muatLagi", contentType = TIPE_MUAT_LAGI) { SkeletonBaris() }
        }
    }
}

// ---------- Ringkasan ----------

// Kartu saldo aktif, total daur ulang, dan jumlah setoran bulan ini.
@Composable
private fun Ringkasan(state: TabunganUiState, onLihatRekap: () -> Unit, modifier: Modifier = Modifier) {
    KartuUtama(modifier) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text("Saldo aktif", style = MaterialTheme.typography.labelLarge)
            Text(
                text = formatRupiah(state.user?.saldo ?: 0),
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(12.dp))
            Row {
                StatKecil(
                    label = "Total daur ulang",
                    nilai = formatTotal(state.user?.totalKg ?: 0.0, state.user?.totalLiter ?: 0.0),
                    modifier = Modifier.weight(1f),
                )
                StatKecil("Setoran bulan ini", "${state.setoranBulanIni} kali", Modifier.weight(1f))
            }
            TombolLihatRekap(onLihatRekap, Modifier.align(Alignment.End))
        }
    }
}

// Satu angka kecil dengan labelnya.
@Composable
private fun StatKecil(label: String, nilai: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(nilai, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- Tiket menunggu ----------

/** Tiket yang belum dipindai petugas; ketuk untuk membuka QR-nya lagi. */
@Composable
private fun TiketMenunggu(
    tiket: List<TiketSetor>,
    namaBank: (String) -> String,
    onBuka: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Tiket menunggu dipindai",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        tiket.forEach { t ->
            Kartu(
                onClick = { onBuka(t.id) },
                modifier = Modifier.fillMaxWidth(),
                warna = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.kodeQr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${namaBank(t.bankSampahId)} · s.d. ${formatTanggal(t.berlakuSampai)}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Lihat QR tiket ${t.kodeQr}")
                }
            }
        }
    }
}

// ---------- Daftar ----------

// Judul bulan di antara daftar transaksi.
@Composable
private fun HeaderBulan(bulan: YearMonth) {
    Text(
        text = bulan.format(formatBulan),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

// Panah naik hijau untuk setor, panah turun merah untuk pencairan.
@Composable
private fun IkonJenis(jenis: JenisTransaksi, ukuran: Int = 40) {
    val isSetor = jenis == JenisTransaksi.SETOR
    IkonWadah(
        ikon = if (isSetor) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
        latar = if (isSetor) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
        warna = if (isSetor) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        ukuran = ukuran.dp,
        contentDescription = if (isSetor) "Setor" else "Pencairan",
    )
}

// Hijau untuk setor, merah untuk pencairan.
@Composable
private fun warnaNominal(jenis: JenisTransaksi): Color =
    if (jenis == JenisTransaksi.SETOR) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

// "+Rp9.500" untuk setor, "−Rp20.000" untuk pencairan.
private fun teksNominal(t: Transaksi): String =
    (if (t.jenis == JenisTransaksi.SETOR) "+" else "−") + formatRupiah(t.nominal)

// Satu transaksi di daftar; ketuk untuk melihat detail.
@Composable
private fun TransaksiRow(t: Transaksi, onClick: () -> Unit) {
    Kartu(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IkonJenis(t.jenis)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = t.keterangan,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatTanggal(t.tanggal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                BadgeStatus(t.status)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = teksNominal(t),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = warnaNominal(t.jenis),
            )
        }
    }
}

// Label status transaksi dengan warna sesuai statusnya.
@Composable
private fun BadgeStatus(status: StatusTransaksi) {
    val (latar, teks) = when (status) {
        StatusTransaksi.BERHASIL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StatusTransaksi.MENUNGGU_VALIDASI -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        StatusTransaksi.DITOLAK -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        text = status.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = teks,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(latar)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

// ---------- Detail ----------

// Isi panel detail: waktu, Bank Sampah, petugas, dan rincian per jenis sampah.
@Composable
private fun DetailTransaksi(t: Transaksi, state: TabunganUiState) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IkonJenis(t.jenis, ukuran = 56)
        Spacer(Modifier.height(8.dp))
        Text(
            text = teksNominal(t),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = warnaNominal(t.jenis),
        )
        Text(
            text = t.keterangan,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        BadgeStatus(t.status)

        HorizontalDivider(Modifier.padding(vertical = 16.dp))

        BarisInfo(Icons.Outlined.AccessTime, "Waktu", formatTanggal(t.tanggal))
        BarisInfo(Icons.Outlined.Storefront, "Bank Sampah", state.bankById(t.bankSampahId)?.nama ?: "-")
        BarisInfo(Icons.Outlined.Badge, "Petugas", t.petugas ?: "Belum diproses")
        BarisInfo(Icons.Outlined.Tag, "ID transaksi", t.id.uppercase())

        if (t.jenis == JenisTransaksi.SETOR && t.rincian.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Rincian per kategori",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    t.rincian.forEach { item ->
                        val k = state.kategoriById(item.kategoriId)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text(
                                text = k?.nama ?: item.kategoriId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatJumlah(item.jumlah, item.satuan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = formatRupiah(nilaiItem(item, hargaSekarang = k?.hargaPerKg ?: 0)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.widthIn(min = 96.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// Satu baris detail: ikon, label, dan nilainya.
@Composable
private fun BarisInfo(icon: ImageVector, label: String, nilai: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = nilai,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
