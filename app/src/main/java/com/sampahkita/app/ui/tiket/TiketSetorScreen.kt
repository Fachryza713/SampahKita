package com.sampahkita.app.ui.tiket

import android.content.ClipData
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.domain.statusOperasional
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.formatJumlah
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggal
import com.sampahkita.app.ui.common.formatTotal
import com.sampahkita.app.ui.common.kategoriIcon
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KartuUtama
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.ModifierTombolStepper
import com.sampahkita.app.ui.components.SkeletonBox
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.ringkasanBank
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.LocalKedalaman
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import com.sampahkita.app.ui.theme.warnaKategori
import com.sampahkita.app.util.buatIsiQr
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZonedDateTime
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TiketSetorScreen(
    onKembaliKeBeranda: () -> Unit,
    viewModel: TiketSetorViewModel = viewModel(factory = TiketSetorViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Judul hanya berubah saat berpindah langkah, bukan setiap isian form berubah.
    val judul by remember {
        derivedStateOf { if (uiState.dataOrNull()?.tiketDitampilkan == null) "Setor Sampah" else "Drop-Off Pass" }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current

    LaunchedEffect(Unit) {
        viewModel.pesan.collect { snackbarHostState.showSnackbar(it) }
    }
    // Tiket yang sudah selesai/batal/kedaluwarsa tidak muncul lagi saat tab Setor dibuka kembali.
    // Putar layar (Activity dibuat ulang) bukan berarti meninggalkan layar.
    DisposableEffect(viewModel) {
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.tutupTiketSelesai() }
    }

    fun salinKode(kode: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Kode tiket", kode)))
            // Android 13+ sudah menampilkan konfirmasi sistem sendiri.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) snackbarHostState.showSnackbar("Kode tiket disalin")
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(title = { Text(judul) }, colors = warnaBarAtas())
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                // Pilih bank, chip kategori, daftar berat, estimasi, tombol buat tiket.
                LoadingState {
                    SkeletonKartu(56.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { SkeletonBox(Modifier.weight(1f).height(32.dp), RoundedCornerShape(8.dp)) }
                    }
                    SkeletonKartu(160.dp)
                    SkeletonKartu(72.dp)
                    SkeletonKartu(48.dp)
                }
            },
            kosong = {
                EmptyState(
                    ikon = Icons.Outlined.Storefront,
                    judul = "Belum ada Bank Sampah",
                    deskripsi = "Tiket setor belum bisa dibuat karena belum ada Bank Sampah tujuan.",
                )
            },
        ) { state ->
            AnimatedContent(
                targetState = state.tiketDitampilkan,
                contentKey = { it?.id },
                label = "langkahTiket",
            ) { tiketSaatIni ->
                if (tiketSaatIni == null) {
                    FormTiket(
                        state = state,
                        onPilihBank = viewModel::pilihBank,
                        onToggleKategori = viewModel::toggleKategori,
                        onTambah = viewModel::tambah,
                        onKurangi = viewModel::kurangi,
                        onBuatTiket = viewModel::buatTiket,
                    )
                } else {
                    DropOffPass(
                        tiket = tiketSaatIni,
                        state = state,
                        onBatalkan = viewModel::batalkanTiket,
                        onKembaliKeBeranda = {
                            viewModel.tutupTiketSelesai()
                            onKembaliKeBeranda()
                        },
                        onBuatTiketBaru = viewModel::tutupTiketSelesai,
                        onSalinKode = ::salinKode,
                    )
                }
            }
        }
    }
}

// ================= Langkah 1 — Form tiket =================

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FormTiket(
    state: TiketSetorUiState,
    onPilihBank: (BankSampah) -> Unit,
    onToggleKategori: (String) -> Unit,
    onTambah: (String) -> Unit,
    onKurangi: (String) -> Unit,
    onBuatTiket: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) {
        LabelLangkah("Langkah 1 dari 2 · Isi tiket setor")

        JudulBagian("Bank Sampah tujuan")
        PilihBankDropdown(state.bankList, state.bankTerpilih, onPilihBank)

        JudulBagian("Kategori sampah")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            state.kategori.forEach { k ->
                val terpilih = k.id in state.dipilih
                FilterChip(
                    selected = terpilih,
                    onClick = { onToggleKategori(k.id) },
                    label = { Text(k.nama) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (terpilih) Icons.Filled.Check else kategoriIcon(k.ikon),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = LocalKedalaman.current.kartu,
                        iconColor = warnaKategori(k.id),
                    ),
                )
            }
        }

        if (state.dipilih.isNotEmpty()) {
            JudulBagian("Perkiraan jumlah")
            Kartu {
                Column(Modifier.padding(vertical = 4.dp)) {
                    state.kategori.filter { it.id in state.dipilih }.forEach { k ->
                        val berat = state.dipilih.getValue(k.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(k.nama, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = formatHargaSatuan(k.hargaPerKg, k.satuan),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { onKurangi(k.id) },
                                enabled = berat > TiketSetorViewModel.MIN_KG,
                                modifier = ModifierTombolStepper,
                            ) { Icon(Icons.Outlined.Remove, contentDescription = "Kurangi ${k.nama}") }
                            Text(
                                text = formatJumlah(berat, k.satuan),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                // 60dp + ruang sentuh tombol (2 × 6dp) = lebar 72dp semula; melebar
                                // sendiri jika font sistem diperbesar agar "100,0 kg" tidak terpotong.
                                modifier = Modifier.widthIn(min = 60.dp),
                            )
                            FilledTonalIconButton(
                                onClick = { onTambah(k.id) },
                                enabled = berat < TiketSetorViewModel.MAX_KG,
                                modifier = ModifierTombolStepper,
                            ) { Icon(Icons.Outlined.Add, contentDescription = "Tambah ${k.nama}") }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // Ringkasan estimasi
        KartuUtama {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Ringkasan", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "${state.dipilih.size} kategori · ${formatTotal(state.totalKg, state.totalLiter)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Estimasi nilai: ${formatRupiah(state.estimasi)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Nilai akhir mengikuti hasil timbangan petugas.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onBuatTiket,
            enabled = state.bisaBuatTiket,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (state.isMembuat) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            } else {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buat Tiket")
            }
        }
        if (state.dipilih.isEmpty()) {
            Text(
                text = "Pilih minimal satu kategori sampah.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun PilihBankDropdown(
    bankList: List<BankSampah>,
    terpilih: BankSampah?,
    onPilih: (BankSampah) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Kartu(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = terpilih?.nama ?: "Pilih Bank Sampah",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Pilih Bank Sampah")
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            // Status dihitung saat menu dibuka (jam & zona waktu HP).
            val sekarang = ZonedDateTime.now()
            bankList.forEach { bank ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(bank.nama)
                            Text(
                                text = ringkasanBank(bank, statusOperasional(bank, sekarang)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onPilih(bank)
                        expanded = false
                    },
                )
            }
        }
    }
}

// ================= Langkah 2 — Drop-Off Pass =================

@Composable
private fun DropOffPass(
    tiket: TiketSetor,
    state: TiketSetorUiState,
    onBatalkan: () -> Unit,
    onKembaliKeBeranda: () -> Unit,
    onBuatTiketBaru: () -> Unit,
    onSalinKode: (String) -> Unit,
) {
    val jam = rememberJamDetik()
    // Berubah sekali saat masa berlaku habis, bukan setiap detik.
    val status by remember(tiket) { derivedStateOf { tiket.statusPada(jam.value) } }

    if (status == StatusTiket.SELESAI) {
        SetoranDikonfirmasi(tiket, onKembaliKeBeranda)
    } else {
        KartuDropOffPass(
            tiket = tiket,
            status = status,
            jam = jam,
            state = state,
            onBatalkan = onBatalkan,
            onKembaliKeBeranda = onKembaliKeBeranda,
            onBuatTiketBaru = onBuatTiketBaru,
            onSalinKode = onSalinKode,
        )
    }
}

@Composable
private fun KartuDropOffPass(
    tiket: TiketSetor,
    status: StatusTiket,
    jam: State<LocalDateTime>,
    state: TiketSetorUiState,
    onBatalkan: () -> Unit,
    onKembaliKeBeranda: () -> Unit,
    onBuatTiketBaru: () -> Unit,
    onSalinKode: (String) -> Unit,
) {
    var konfirmasiBatal by rememberSaveable { mutableStateOf(false) }
    val bank = state.bankById(tiket.bankSampahId)
    val menunggu = status == StatusTiket.MENUNGGU

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (menunggu) LabelLangkah("Langkah 2 dari 2 · Tiket siap dipindai")

        Kartu(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = bank?.nama ?: tiket.bankSampahId,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    BadgeStatusTiket(status)
                }
                Spacer(Modifier.height(16.dp))

                if (menunggu) {
                    // Layar terang & tidak mati hanya selama QR tampil.
                    LayarTerangSelamaTampil()
                    val isiQr = remember(tiket.id, tiket.kodeQr) { buatIsiQr(tiket) }
                    QrTiket(isi = isiQr, contentDescription = "QR tiket ${tiket.kodeQr}")
                } else {
                    TiketTidakBerlaku(status, tiket.berlakuSampai)
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tiket.kodeQr,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (menunggu) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (menunggu) {
                        IconButton(onClick = { onSalinKode(tiket.kodeQr) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Salin kode tiket")
                        }
                    }
                }
                if (menunggu) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Berlaku sampai ${formatTanggal(tiket.berlakuSampai)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SisaWaktu(jam, tiket.berlakuSampai)
                }

                HorizontalDivider(Modifier.padding(vertical = 16.dp))

                // Rincian kategori
                Text(
                    text = "Rincian setoran",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                var total = 0L
                tiket.items.forEach { item ->
                    val k = state.kategoriById(item.kategoriId)
                    val nilai = ((k?.hargaPerKg ?: 0L) * item.perkiraanKg).roundToLong()
                    total += nilai
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = k?.nama ?: item.kategoriId,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatJumlah(item.perkiraanKg, item.satuan),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = formatRupiah(nilai),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 96.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(
                        text = "Estimasi nilai",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatRupiah(total),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (menunggu) {
            Spacer(Modifier.height(12.dp))
            // Instruksi
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(12.dp),
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Tunjukkan QR ini ke petugas Bank Sampah untuk dipindai. Layar otomatis dibuat terang.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(onClick = onKembaliKeBeranda, modifier = Modifier.fillMaxWidth()) {
                Icon(IkonSampahKita.Beranda, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kembali ke Beranda")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { konfirmasiBatal = true },
                enabled = !state.isMembatalkan,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.isMembatalkan) "Membatalkan…" else "Batalkan Tiket") }
        } else {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBuatTiketBaru, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buat Tiket Baru")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onKembaliKeBeranda, modifier = Modifier.fillMaxWidth()) {
                Text("Kembali ke Beranda")
            }
        }
    }

    if (konfirmasiBatal) {
        AlertDialog(
            onDismissRequest = { konfirmasiBatal = false },
            title = { Text("Batalkan tiket?") },
            text = { Text("Tiket ${tiket.kodeQr} akan dibatalkan dan tidak bisa dipindai lagi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        konfirmasiBatal = false
                        onBatalkan()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Ya, batalkan") }
            },
            dismissButton = {
                TextButton(onClick = { konfirmasiBatal = false }) { Text("Tidak") }
            },
        )
    }
}

/** Dibaca di sini saja, agar hanya teks ini yang berubah setiap detik. */
@Composable
private fun SisaWaktu(jam: State<LocalDateTime>, berlakuSampai: String) {
    val sisa = teksSisaWaktu(berlakuSampai, jam.value) ?: return
    Text(
        text = "Sisa waktu $sisa",
        style = MaterialTheme.typography.labelLarge,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp),
    )
}

/** Pengganti QR saat tiket BATAL/KEDALUWARSA: QR disembunyikan agar tidak dipindai. */
@Composable
private fun TiketTidakBerlaku(status: StatusTiket, berlakuSampai: String) {
    val dibatalkan = status == StatusTiket.BATAL
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(24.dp),
    ) {
        Icon(
            imageVector = if (dibatalkan) Icons.Outlined.Block else Icons.Outlined.TimerOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (dibatalkan) "Tiket dibatalkan" else "Tiket kedaluwarsa",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (dibatalkan) {
                "QR tiket ini tidak bisa dipindai lagi. Buat tiket baru untuk menyetor sampah."
            } else {
                "Masa berlaku habis pada ${formatTanggal(berlakuSampai)}. Buat tiket baru untuk menyetor sampah."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Petugas sudah mengonfirmasi: QR diganti ringkasan setoran. */
@Composable
private fun SetoranDikonfirmasi(tiket: TiketSetor, onKembaliKeBeranda: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 32.dp, bottom = 24.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(72.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Setoran dikonfirmasi",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = tiket.kodeQr,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Kartu(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "+${formatRupiah(tiket.total ?: 0)}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Total ${formatTotal(tiket.totalKgAktual, tiket.totalLiterAktual)} · saldo sudah bertambah",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onKembaliKeBeranda, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(IkonSampahKita.Beranda, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kembali ke Beranda")
        }
    }
}

@Composable
fun BadgeStatusTiket(status: StatusTiket) {
    val c = MaterialTheme.colorScheme
    val (teks, latar, warnaTeks) = when (status) {
        StatusTiket.MENUNGGU -> Triple("Menunggu", c.tertiaryContainer, c.onTertiaryContainer)
        StatusTiket.SELESAI -> Triple("Selesai", c.primaryContainer, c.onPrimaryContainer)
        StatusTiket.BATAL -> Triple("Dibatalkan", c.errorContainer, c.onErrorContainer)
        StatusTiket.KEDALUWARSA -> Triple("Kedaluwarsa", c.surfaceVariant, c.onSurfaceVariant)
    }
    Text(
        text = teks,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = warnaTeks,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(latar)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun LabelLangkah(teks: String) {
    Text(
        text = teks,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    )
}

@Composable
private fun JudulBagian(teks: String) {
    Text(
        text = teks,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}
