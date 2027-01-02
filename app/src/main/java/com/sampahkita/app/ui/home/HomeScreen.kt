package com.sampahkita.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.domain.StatusOperasional
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.formatJarak
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggal
import com.sampahkita.app.ui.common.formatTotal
import com.sampahkita.app.ui.components.AvatarProfil
import com.sampahkita.app.ui.components.BadgeStatusBank
import com.sampahkita.app.ui.components.IkonKategori
import com.sampahkita.app.ui.components.IkonWadah
import com.sampahkita.app.ui.components.InfoKecil
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KartuKosong
import com.sampahkita.app.ui.components.KartuUtama
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonBox
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.notifikasi.LoncengNotifikasi
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.ThemeToggleButton
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas

// Beranda nasabah: saldo, tiket aktif, aksi cepat, harga hari ini, Bank Sampah terdekat, dan aktivitas terakhir.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onBukaNotifikasi: () -> Unit,
    onNavigate: (Screen) -> Unit,
    /** Buka Drop-Off Pass (QR) tiket ini. */
    onBukaTiket: (tiketId: String) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val jumlahBelumDibaca by viewModel.jumlahBelumDibaca.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    // Dibaca di judul TopAppBar saja: berubah hanya saat nama berganti, bukan setiap uiState berubah.
    val salam by remember {
        derivedStateOf { uiState.dataOrNull()?.user?.let { "Halo, ${it.namaDepan()}" } ?: "Halo" }
    }
    // Avatar hanya rekomposisi saat uid/nama/foto berubah.
    val avatar by remember {
        derivedStateOf { uiState.dataOrNull()?.user?.let { Triple(it.id, it.nama, it.fotoVersi) } }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                navigationIcon = {
                    avatar?.let { (uid, nama, fotoVersi) ->
                        AvatarProfil(
                            uid = uid,
                            nama = nama,
                            fotoVersi = fotoVersi,
                            size = 36.dp,
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = salam,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Yuk setor sampah hari ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    ThemeToggleButton(isDark = isDark, onToggle = onToggleTheme)
                    LoncengNotifikasi(jumlahBelumDibaca = jumlahBelumDibaca, onClick = onBukaNotifikasi)
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            KontenUiState(
                uiState = uiState,
                onCobaLagi = viewModel::refresh,
                loading = { HomeSkeleton() },
            ) { state ->
                HomeContent(state = state, onNavigate = onNavigate, onBukaTiket = onBukaTiket)
            }
        }
    }
}

// "Rina Lestari" menjadi "Rina".
private fun User.namaDepan(): String = nama.substringBefore(' ')

// Isi beranda yang bisa di-scroll, disusun per bagian.
@Composable
private fun HomeContent(
    state: HomeUiState,
    onNavigate: (Screen) -> Unit,
    onBukaTiket: (tiketId: String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(contentType = "saldo") {
            SaldoCard(
                saldo = state.user?.saldo ?: 0,
                totalKg = state.user?.totalKg ?: 0.0,
                totalLiter = state.user?.totalLiter ?: 0.0,
                onCairkan = { onNavigate(Screen.Pencairan) },
                onRiwayat = { onNavigate(Screen.Tabungan) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        state.tiketAktif?.let { tiket ->
            item(key = "tiketAktif", contentType = "tiketAktif") {
                TiketAktifCard(
                    tiket = tiket,
                    namaBank = state.namaBank(tiket.bankSampahId),
                    onClick = { onBukaTiket(tiket.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        item(contentType = "aksiCepat") {
            AksiCepat(onNavigate = onNavigate, modifier = Modifier.padding(horizontal = 16.dp))
        }
        item(contentType = "hargaHariIni") {
            SectionHeader(judul = "Harga Hari Ini", onLihatSemua = { onNavigate(Screen.Katalog) })
            LazyRow(
                // Ruang bawah untuk bayangan kartu.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.kategori, key = { it.id }) { KategoriCard(it) }
            }
        }
        state.bankTerdekat?.let { bank ->
            item(contentType = "bankTerdekat") {
                SectionHeader(judul = "Bank Sampah Terdekat")
                BankTerdekatCard(
                    bank = bank,
                    status = state.statusBankTerdekat,
                    onLihatPeta = { onNavigate(Screen.Peta) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        item(contentType = "aktivitas") {
            SectionHeader(judul = "Aktivitas Terakhir", onLihatSemua = { onNavigate(Screen.Tabungan) })
            if (state.transaksiTerakhir.isEmpty()) {
                KartuKosong(
                    ikon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    teks = "Belum ada aktivitas. Setoran pertamamu akan muncul di sini.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            } else {
                // Satu kartu untuk semua: hanya beberapa baris, jadi tidak perlu item terpisah.
                Kartu(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    state.transaksiTerakhir.forEachIndexed { i, transaksi ->
                        if (i > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 64.dp, end = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }
                        TransaksiItem(transaksi)
                    }
                }
            }
        }
    }
}

// ---------- Kartu Saldo ----------

// Kartu hijau berisi saldo, total daur ulang, serta tombol Cairkan dan Riwayat.
@Composable
private fun SaldoCard(
    saldo: Long,
    totalKg: Double,
    totalLiter: Double,
    onCairkan: () -> Unit,
    onRiwayat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KartuUtama(modifier) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IkonSampahKita.Tabungan, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Saldo Tabungan", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                // Badge aksen kuning khas saldo
                Text(
                    text = "Eco-Passbook",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.tertiary)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatRupiah(saldo),
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Recycling, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Total daur ulang ${formatTotal(totalKg, totalLiter)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onCairkan,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    // Kuning = warna khas saldo, dan paling menonjol di atas gradasi hijau.
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ),
                    modifier = Modifier.weight(1f),
                ) { Text("Cairkan", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onRiwayat,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                    border = BorderStroke(1.dp, LocalContentColor.current.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f),
                ) { Text("Riwayat") }
            }
        }
    }
}

// ---------- Tiket aktif ----------

// Nama Bank Sampah dari id-nya.
private fun HomeUiState.namaBank(id: String): String =
    semuaBank.firstOrNull { it.id == id }?.nama ?: "Bank Sampah"

// Kartu tiket yang belum dipindai; ketuk untuk membuka QR-nya lagi.
@Composable
private fun TiketAktifCard(
    tiket: TiketSetor,
    namaBank: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Kartu(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        warna = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Tiket setor aktif", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = tiket.kodeQr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = namaBank,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Berlaku s.d. ${formatTanggal(tiket.berlakuSampai)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Lihat QR tiket")
        }
    }
}

// ---------- Aksi Cepat ----------

/** [warna] = pasangan latar dan ikon, supaya tiap aksi mudah dikenali. */
private data class AksiItem(
    val label: String,
    val icon: ImageVector,
    val tujuan: Screen,
    val warna: (ColorScheme) -> Pair<Color, Color>,
)

// Isi tombol aksi cepat beserta halaman tujuannya.
private val aksiCepat = listOf(
    AksiItem("Setor Sampah", IkonSampahKita.Setor, Screen.TiketSetor) { it.primary to it.onPrimary },
    AksiItem("Peta Bank Sampah", IkonSampahKita.Peta, Screen.Peta) { it.secondaryContainer to it.onSecondaryContainer },
    AksiItem("Katalog Harga", IkonSampahKita.Katalog, Screen.Katalog) { it.tertiaryContainer to it.onTertiaryContainer },
    AksiItem("Riwayat", Icons.AutoMirrored.Outlined.ReceiptLong, Screen.Tabungan) { it.primaryContainer to it.onPrimaryContainer },
)

// Deretan tombol pintas di beranda.
@Composable
private fun AksiCepat(onNavigate: (Screen) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = "Aksi Cepat",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        Kartu(Modifier.fillMaxWidth()) {
            // Huruf besar di HP: 2 x 2, supaya label tidak terpotong.
            val perBaris = if (LocalDensity.current.fontScale > 1.5f) 2 else aksiCepat.size
            Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                aksiCepat.chunked(perBaris).forEach { baris ->
                    Row {
                        baris.forEach { aksi ->
                            val (latar, warnaIkon) = aksi.warna(MaterialTheme.colorScheme)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigate(aksi.tujuan) }
                                    .padding(vertical = 4.dp),
                            ) {
                                IkonWadah(aksi.icon, latar = latar, warna = warnaIkon, ukuran = 52.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = aksi.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    minLines = if (perBaris == 2) 1 else 2,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Harga Hari Ini ----------

// Judul bagian, dengan tombol "Lihat semua" jika ada tujuannya.
@Composable
private fun SectionHeader(judul: String, onLihatSemua: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp)
            .heightIn(min = 40.dp),
    ) {
        Text(
            text = judul,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (onLihatSemua != null) {
            TextButton(onClick = onLihatSemua) { Text("Lihat semua") }
        }
    }
}

// Kartu kecil satu jenis sampah dan harganya hari ini.
@Composable
private fun KategoriCard(kategori: KategoriSampah) {
    Kartu(
        modifier = Modifier.width(128.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            IkonKategori(kategori.id, kategori.ikon, ukuran = 44.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = kategori.nama,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatHargaSatuan(kategori.hargaPerKg, kategori.satuan),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// ---------- Bank Sampah Terdekat ----------

// Kartu Bank Sampah terdekat: status buka, jarak, dan tombol ke peta.
@Composable
private fun BankTerdekatCard(
    bank: BankSampah,
    status: StatusOperasional?,
    onLihatPeta: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Kartu(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IkonWadah(
                ikon = Icons.Outlined.Storefront,
                latar = MaterialTheme.colorScheme.secondaryContainer,
                warna = MaterialTheme.colorScheme.onSecondaryContainer,
                ukuran = 48.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = bank.nama,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                status?.let {
                    Spacer(Modifier.height(4.dp))
                    BadgeStatusBank(it.status)
                }
                Spacer(Modifier.height(4.dp))
                bank.jarakKm?.let { InfoKecil(Icons.Outlined.NearMe, formatJarak(it)) }
                status?.keterangan?.let { InfoKecil(Icons.Outlined.AccessTime, it) }
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onLihatPeta,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) { Text("Lihat Peta") }
        }
    }
}

// ---------- Aktivitas Terakhir ----------

// Satu baris aktivitas: setoran (+, hijau) atau pencairan (−, merah).
@Composable
private fun TransaksiItem(transaksi: Transaksi) {
    val isSetor = transaksi.jenis == JenisTransaksi.SETOR
    // Setor = saldo naik (hijau/primary), pencairan = saldo turun (merah/error).
    val warna = if (isSetor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val latarIkon = if (isSetor) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
    val warnaIkon = if (isSetor) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer

    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IkonWadah(
            ikon = if (isSetor) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
            latar = latarIkon,
            warna = warnaIkon,
            contentDescription = if (isSetor) "Setor" else "Pencairan",
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = transaksi.keterangan,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatTanggal(transaksi.tanggal),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = (if (isSetor) "+" else "−") + formatRupiah(transaksi.nominal),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = warna,
        )
    }
}

// ---------- Skeleton ----------

/** Kartu saldo, aksi cepat, harga hari ini, bank terdekat, lalu aktivitas terakhir. */
@Composable
private fun HomeSkeleton() {
    LoadingState {
        SkeletonKartu(196.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { SkeletonBox(Modifier.weight(1f).height(96.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { SkeletonBox(Modifier.weight(1f).height(120.dp)) }
        }
        SkeletonKartu(96.dp)
        repeat(3) { SkeletonBaris() }
    }
}
