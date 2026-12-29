package com.sampahkita.app.ui.katalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.ui.common.PilihBankDropdown
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatAngkaJumlah
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggalPanjang
import com.sampahkita.app.ui.common.kategoriIcon
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.ModifierTombolStepper
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.SkeletonTeks

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KatalogScreen(
    onBack: () -> Unit,
    onBuatTiket: (bankSampahId: String?, items: Map<String, Double>) -> Unit,
    viewModel: KatalogViewModel = viewModel(factory = KatalogViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Nilai turunan simulasi: bagian yang membacanya hanya rekomposisi saat nilainya berubah,
    // bukan di setiap ketikan berat.
    val totalEstimasi by remember { derivedStateOf { uiState.dataOrNull()?.totalEstimasi ?: 0L } }
    val adaIsian by remember { derivedStateOf { uiState.dataOrNull()?.itemTerisi?.isNotEmpty() == true } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Katalog Harga") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                // Judul + tanggal, pilih bank, daftar harga per kategori.
                LoadingState {
                    SkeletonTeks(Modifier.fillMaxWidth(0.6f), tinggi = 24.dp)
                    SkeletonTeks(Modifier.fillMaxWidth(0.4f))
                    SkeletonKartu(56.dp)
                    repeat(5) { SkeletonBaris() }
                }
            },
            kosong = {
                EmptyState(
                    ikon = Icons.Outlined.Storefront,
                    judul = "Katalog belum tersedia",
                    deskripsi = "Belum ada Bank Sampah atau kategori sampah.",
                )
            },
        ) { state ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(contentType = "judul") {
                    Text(
                        text = "Harga Sampah Hari Ini",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = formatTanggalPanjang(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item(contentType = "pilihBank") {
                    PilihBankDropdown(
                        bankList = state.bankList,
                        terpilih = state.bankTerpilih,
                        onPilih = viewModel::pilihBank,
                    )
                }
                items(state.kategori, key = { it.id }, contentType = { "harga" }) { KategoriHargaItem(it) }
                item(contentType = "simulasi") {
                    SimulasiCard(
                        state = state,
                        totalEstimasi = { totalEstimasi },
                        adaIsian = { adaIsian },
                        onTambah = viewModel::tambah,
                        onKurangi = viewModel::kurangi,
                        onInput = viewModel::onInputBerat,
                        onReset = viewModel::reset,
                        onBuatTiket = { onBuatTiket(state.bankTerpilih?.id, state.itemTerisi) },
                    )
                }
            }
        }
    }
}

@Composable
private fun KategoriIkon(kategori: KategoriSampah, ukuran: Int = 40) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ukuran.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        Icon(
            imageVector = kategoriIcon(kategori.ikon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size((ukuran * 0.55f).dp),
        )
    }
}

@Composable
private fun KategoriHargaItem(kategori: KategoriSampah) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            KategoriIkon(kategori)
            Spacer(Modifier.width(12.dp))
            Text(
                text = kategori.nama,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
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

@Composable
private fun SimulasiCard(
    state: KatalogUiState,
    totalEstimasi: () -> Long,
    adaIsian: () -> Boolean,
    onTambah: (String) -> Unit,
    onKurangi: (String) -> Unit,
    onInput: (String, String) -> Unit,
    onReset: () -> Unit,
    onBuatTiket: () -> Unit,
) {
    Card(
        modifier = Modifier.padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Simulasi Pendapatan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                // Selalu ada (hanya nonaktif) agar tata letak tidak bergeser.
                TombolReset(aktif = adaIsian, onClick = onReset)
            }
            Text(
                text = "Masukkan perkiraan jumlah per kategori dalam kg atau liter (langkah 0,5, maks 100).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.height(8.dp))

            state.kategori.forEach { kategori ->
                BeratRow(
                    kategori = kategori,
                    berat = state.berat[kategori.id] ?: 0.0,
                    teks = state.inputTeks[kategori.id].orEmpty(),
                    melebihiMaks = kategori.id in state.melebihiMaks,
                    onTambah = { onTambah(kategori.id) },
                    onKurangi = { onKurangi(kategori.id) },
                    onInput = { onInput(kategori.id, it) },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
            )
            TeksEstimasi(totalEstimasi)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Nilai akhir mengikuti hasil timbangan petugas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Spacer(Modifier.height(16.dp))
            TombolBuatTiket(aktif = adaIsian, onClick = onBuatTiket)
        }
    }
}

/*
 * Tiga bagian di bawah membaca nilai turunan lewat lambda di dalam scope-nya sendiri, sehingga
 * di-skip saat kartu simulasi rekomposisi karena berat berubah, dan hanya digambar ulang saat
 * total/aktifnya benar-benar berubah.
 */

@Composable
private fun TombolReset(aktif: () -> Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = aktif()) { Text("Reset") }
}

@Composable
private fun TeksEstimasi(totalEstimasi: () -> Long) {
    Text(
        text = "Estimasi pendapatan: ${formatRupiah(totalEstimasi())}",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

@Composable
private fun TombolBuatTiket(aktif: () -> Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = aktif(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Outlined.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Buat Tiket Setor")
    }
}

@Composable
private fun BeratRow(
    kategori: KategoriSampah,
    berat: Double,
    teks: String,
    melebihiMaks: Boolean,
    onTambah: () -> Unit,
    onKurangi: () -> Unit,
    onInput: (String) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KategoriIkon(kategori, ukuran = 32)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = kategori.nama,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRupiah((berat * kategori.hargaPerKg).toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                )
            }
            FilledTonalIconButton(onClick = onKurangi, enabled = berat > 0.0, colors = stepperColors(), modifier = ModifierTombolStepper) {
                Icon(Icons.Outlined.Remove, contentDescription = "Kurangi ${kategori.nama}")
            }
            OutlinedTextField(
                value = teks,
                onValueChange = onInput,
                placeholder = {
                    Text("0", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                },
                singleLine = true,
                isError = melebihiMaks,
                textStyle = TextStyle(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                // Lebar tampil sama seperti sebelumnya (80dp dikurangi padding 2 × 4dp).
                modifier = Modifier.width(72.dp),
            )
            FilledTonalIconButton(onClick = onTambah, enabled = berat < MAKS_KG, colors = stepperColors(), modifier = ModifierTombolStepper) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah ${kategori.nama}")
            }
            Text(
                text = kategori.satuan.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                // "L" lebih sempit dari "kg": lebar minimum menjaga tombol antarbaris tetap sejajar.
                modifier = Modifier.widthIn(min = 16.dp),
            )
        }
        if (melebihiMaks) {
            Text(
                text = "Maksimal ${formatAngkaJumlah(MAKS_KG)} ${kategori.satuan.label} per kategori",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 40.dp),
            )
        }
    }
}

/** Tombol stepper kontras di atas kartu secondaryContainer. */
@Composable
private fun stepperColors() = IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
