package com.sampahkita.app.ui.petugas.scan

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.formatJumlah
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTotal
import com.sampahkita.app.ui.components.AvatarProfil
import com.sampahkita.app.ui.components.ErrorState
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.PesanButuhKoneksi
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import kotlin.math.roundToLong

// Halaman Scan & Timbang: pindai QR tiket, isi berat asli, lalu konfirmasi setoran.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(viewModel: ScanViewModel = viewModel(factory = ScanViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fokusKode = remember { FocusRequester() }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { pesan ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(pesan)
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Scan & Timbang") }, colors = warnaBarAtas()) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val hasil = state.hasil) {
                is HasilScan.Sukses -> LayarSukses(hasil, onBerikutnya = viewModel::reset)
                else -> {
                    if (state.tampilKamera) {
                        PemindaiQr(
                            aktif = state.kameraAktif,
                            keterangan = when {
                                state.isMencari -> "Memeriksa tiket…"
                                state.jedaKamera -> "Pemindaian dijeda"
                                else -> "Arahkan kamera ke QR tiket nasabah"
                            },
                            onQrTerbaca = { teks ->
                                // Getar singkat hanya untuk QR tiket SampahKita.
                                if (viewModel.onQrTerbaca(teks)) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            },
                            onKetikManual = {
                                fokusKode.requestFocus()
                                keyboard?.show()
                            },
                        )
                    }
                    // Input kode manual
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.kodeInput,
                            onValueChange = viewModel::onKodeChange,
                            label = { Text("Masukkan kode tiket manual") },
                            placeholder = { Text("SK-20261120-0012") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Search,
                            ),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                viewModel.cari()
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(fokusKode),
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.cari()
                            },
                            enabled = !state.isMencari,
                            modifier = Modifier.heightIn(min = 56.dp).padding(top = 6.dp),
                        ) {
                            if (state.isMencari) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                            } else {
                                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cari")
                            }
                        }
                    }
                    when {
                        // Bentuk skeleton mengikuti formulir timbangan yang akan muncul.
                        state.isMencari -> LoadingState(contentPadding = PaddingValues(0.dp)) {
                            SkeletonBaris()
                            repeat(2) { SkeletonKartu(56.dp) }
                            SkeletonKartu(48.dp)
                        }
                        hasil is HasilScan.Gagal && hasil.bisaDicobaLagi -> ErrorState(hasil.pesan, onCobaLagi = viewModel::cobaLagi)
                        hasil is HasilScan.Gagal -> PesanTiketDitolak(hasil.pesan)
                        hasil is HasilScan.Ditemukan -> FormTimbangan(
                            hasil = hasil,
                            state = state,
                            onBeratChange = viewModel::onBeratChange,
                            onKonfirmasi = {
                                focusManager.clearFocus()
                                viewModel.konfirmasiSetoran()
                            },
                        )
                        else -> Unit
                    }
                    // Kamera dijeda setelah QR terbaca, atau formulir timbangan terbuka.
                    if (!state.isMencari && (state.jedaKamera || hasil is HasilScan.Ditemukan)) {
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.reset()
                            },
                            enabled = !state.isMenyimpan,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(IkonSampahKita.Scan, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scan berikutnya")
                        }
                    }
                }
            }
        }
    }
}

/** Tiket tidak bisa diproses (tidak ditemukan, sudah dipakai, kedaluwarsa, unit lain). */
@Composable
private fun PesanTiketDitolak(pesan: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(12.dp),
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
        Spacer(Modifier.width(8.dp))
        Text(pesan, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
    }
}

// Formulir berat hasil timbangan; total rupiah dihitung otomatis.
@Composable
private fun FormTimbangan(
    hasil: HasilScan.Ditemukan,
    state: ScanUiState,
    onBeratChange: (String, String) -> Unit,
    onKonfirmasi: () -> Unit,
) {
    Kartu {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarProfil(
                    uid = hasil.tiket.nasabahId,
                    nama = hasil.namaNasabah,
                    fotoVersi = state.fotoVersiNasabah,
                    size = 40.dp,
                    contentDescription = "Foto profil ${hasil.namaNasabah}",
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = hasil.namaNasabah,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = hasil.tiket.kodeQr,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(
                text = "Masukkan jumlah aktual hasil timbangan atau takaran",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            hasil.tiket.items.forEach { item ->
                val k = hasil.kategori.firstOrNull { it.id == item.kategoriId }
                val teks = state.beratInput[item.kategoriId].orEmpty()
                val valid = parseBerat(teks)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(k?.nama ?: item.kategoriId, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = "Perkiraan ${formatJumlah(item.perkiraanKg, item.satuan)} · ${formatHargaSatuan(k?.hargaPerKg ?: 0, item.satuan)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "= ${formatRupiah(((valid ?: 0.0) * (k?.hargaPerKg ?: 0)).roundToLong())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedTextField(
                        value = teks,
                        onValueChange = { onBeratChange(item.kategoriId, it) },
                        suffix = { Text(item.satuan.label) },
                        singleLine = true,
                        isError = valid == null,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(120.dp),
                    )
                }
            }
            if (state.beratValid == null) {
                Text(
                    text = pesanJumlahTidakValid(state.satuanTidakValid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Row {
                Text(
                    text = "Total dibayarkan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatRupiah(state.total),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onKonfirmasi,
                enabled = state.bisaKonfirmasi,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                if (state.isMenyimpan) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                } else {
                    Text("Konfirmasi Setoran")
                }
            }
            if (!state.online) PesanButuhKoneksi(Modifier.padding(top = 8.dp))
        }
    }
}

// Tampil setelah setoran tersimpan: ringkasan dan tombol scan berikutnya.
@Composable
private fun LayarSukses(hasil: HasilScan.Sukses, onBerikutnya: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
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
            text = "Setoran berhasil!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = hasil.kode,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Kartu(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BarisRingkas("Nasabah", hasil.namaNasabah)
                BarisRingkas("Total sampah", formatTotal(hasil.totalKg, hasil.totalLiter))
                BarisRingkas("Saldo nasabah bertambah", formatRupiah(hasil.nominal), tebal = true)
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBerikutnya, modifier = Modifier.fillMaxWidth()) {
            Icon(IkonSampahKita.Scan, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Scan tiket berikutnya")
        }
    }
}

// Satu baris ringkasan: label di kiri, nilai di kanan.
@Composable
private fun BarisRingkas(label: String, nilai: String, tebal: Boolean = false) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(
            text = nilai,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (tebal) FontWeight.Bold else FontWeight.Medium,
            color = if (tebal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
