package com.sampahkita.app.ui.rekap

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sampahkita.app.domain.PeriodeRekap
import com.sampahkita.app.domain.kePemilih
import com.sampahkita.app.domain.rentangValid
import com.sampahkita.app.domain.tanggalDariPemilih
import com.sampahkita.app.ui.common.LocaleIndonesia
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

/** Tahun paling awal di pemilih rentang tanggal, dihitung mundur dari tahun ini. */
private const val TAHUN_KE_BELAKANG = 10

/** "Bulanan" / "Pilih tanggal", lalu judul periode yang bisa diketuk untuk menggantinya. */
@Composable
fun PemilihPeriode(
    pilihan: PilihanPeriode,
    hariIni: LocalDate,
    viewModel: RekapViewModel,
    modifier: Modifier = Modifier,
) {
    var dialogBulan by rememberSaveable { mutableStateOf(false) }
    var dialogRentang by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ModePeriode.entries.forEachIndexed { i, mode ->
                SegmentedButton(
                    selected = pilihan.mode == mode,
                    onClick = {
                        when (mode) {
                            ModePeriode.BULANAN -> viewModel.pakaiBulanan()
                            // Belum ada rentang, atau ketukan kedua: buka kalendernya.
                            ModePeriode.RENTANG ->
                                if (pilihan.mode == mode || !viewModel.pakaiRentangTersimpan()) dialogRentang = true
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(i, ModePeriode.entries.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(mode.label) }
            }
        }
        Spacer(Modifier.size(8.dp))
        val judul = judulPeriode(pilihan.aktif)
        if (pilihan.mode == ModePeriode.BULANAN) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TombolPanah(kiri = true, "Bulan sebelumnya") { viewModel.geserBulan(-1) }
                TextButton(
                    onClick = { dialogBulan = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    JudulPeriode(judul)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Pilih bulan")
                }
                TombolPanah(kiri = false, "Bulan berikutnya", aktif = pilihan.bulan < YearMonth.from(hariIni)) {
                    viewModel.geserBulan(1)
                }
            }
        } else {
            TextButton(onClick = { dialogRentang = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                JudulPeriode(judul, Modifier.weight(1f, fill = false))
            }
        }
    }

    if (dialogBulan) {
        DialogBulan(
            terpilih = pilihan.bulan,
            bulanIni = YearMonth.from(hariIni),
            onPilih = {
                viewModel.pilihBulan(it)
                dialogBulan = false
            },
            onTutup = { dialogBulan = false },
        )
    }
    if (dialogRentang) {
        DialogRentang(
            awal = pilihan.rentang,
            hariIni = hariIni,
            onTerapkan = { mulai, selesai ->
                viewModel.terapkanRentang(mulai, selesai)
                dialogRentang = false
            },
            onTutup = { dialogRentang = false },
        )
    }
}

// Teks periode yang sedang tampil, mis. "Desember 2026".
@Composable
private fun JudulPeriode(judul: String, modifier: Modifier = Modifier) {
    Text(
        text = judul,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        // Pembaca layar mengumumkan periode baru setelah panah ditekan.
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

// Panah untuk pindah ke bulan/tahun sebelumnya atau berikutnya.
@Composable
private fun TombolPanah(kiri: Boolean, deskripsi: String, aktif: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = aktif, modifier = Modifier.size(48.dp)) {
        Icon(
            if (kiri) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = deskripsi,
        )
    }
}

/** 12 nama bulan dengan panah tahun; bulan yang belum terjadi tidak bisa dipilih. */
@Composable
private fun DialogBulan(
    terpilih: YearMonth,
    bulanIni: YearMonth,
    onPilih: (YearMonth) -> Unit,
    onTutup: () -> Unit,
) {
    var tahun by rememberSaveable { mutableIntStateOf(terpilih.year) }
    // "September" tidak muat di tiga kolom jika huruf sistem diperbesar.
    val kolom = if (LocalDensity.current.fontScale > 1.15f) 2 else 3
    AlertDialog(
        onDismissRequest = onTutup,
        confirmButton = { TextButton(onClick = onTutup) { Text("Batal") } },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TombolPanah(kiri = true, "Tahun sebelumnya") { tahun-- }
                Text(
                    text = "$tahun",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                TombolPanah(kiri = false, "Tahun berikutnya", aktif = tahun < bulanIni.year) { tahun++ }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Month.entries.chunked(kolom).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        baris.forEach { bulan ->
                            val nilai = YearMonth.of(tahun, bulan)
                            TombolBulan(
                                bulan = nilai,
                                dipilih = nilai == terpilih,
                                aktif = nilai <= bulanIni,
                                onClick = { onPilih(nilai) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
    )
}

// Satu bulan di dialog pilih bulan; bulan terpilih berwarna penuh.
@Composable
private fun TombolBulan(
    bulan: YearMonth,
    dipilih: Boolean,
    aktif: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val nama = bulan.month.getDisplayName(TextStyle.FULL_STANDALONE, LocaleIndonesia)
    val isi = PaddingValues(horizontal = 4.dp)
    val ukuran = modifier.heightIn(min = 48.dp).semantics {
        selected = dipilih
        contentDescription = "$nama ${bulan.year}"
    }
    if (dipilih) {
        Button(onClick = onClick, contentPadding = isi, modifier = ukuran) { Text(nama, maxLines = 1) }
    } else {
        TextButton(onClick = onClick, enabled = aktif, contentPadding = isi, modifier = ukuran) { Text(nama, maxLines = 1) }
    }
}

/** Kalender rentang satu layar penuh; maksimal 366 hari dan tidak melewati hari ini. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogRentang(
    awal: PeriodeRekap.Rentang?,
    hariIni: LocalDate,
    onTerapkan: (LocalDate, LocalDate) -> Unit,
    onTutup: () -> Unit,
) {
    Dialog(onDismissRequest = onTutup, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Teks bawaan kalender (nama bulan, "Tanggal mulai") ikut bahasa Indonesia seperti seluruh
        // aplikasi, walau bahasa HP berbeda.
        BahasaIndonesia {
            val state = rememberDateRangePickerState(
                initialSelectedStartDateMillis = awal?.mulai?.kePemilih(),
                initialSelectedEndDateMillis = awal?.selesai?.kePemilih(),
                initialDisplayedMonthMillis = (awal?.mulai ?: hariIni).withDayOfMonth(1).kePemilih(),
                yearRange = hariIni.year - TAHUN_KE_BELAKANG..hariIni.year,
                selectableDates = remember(hariIni) { SampaiHariIni(hariIni) },
            )
            val mulai = state.selectedStartDateMillis?.let(::tanggalDariPemilih)
            val selesai = state.selectedEndDateMillis?.let(::tanggalDariPemilih)
            val terlaluPanjang = mulai != null && selesai != null && !rentangValid(mulai, selesai)

            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        IconButton(onClick = onTutup, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Batal")
                        }
                        Text(
                            text = "Pilih tanggal",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                        TextButton(
                            onClick = { if (mulai != null && selesai != null) onTerapkan(mulai, selesai) },
                            enabled = mulai != null && selesai != null && !terlaluPanjang,
                        ) { Text("Terapkan") }
                    }
                    if (terlaluPanjang) {
                        Text(
                            text = "Rentang maksimal 1 tahun",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(horizontal = 24.dp, vertical = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    DateRangePicker(
                        state = state,
                        title = null,
                        // Pengganti judul bawaan, yang terpotong dua baris dalam bahasa Indonesia.
                        headline = {
                            Text(
                                text = teksRentang(mulai, selesai),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                            )
                        },
                        // Mode ketik bawaan menghapus tanggal akhir saat tanggal mulai diubah, padahal
                        // kolomnya masih terisi, sehingga "Terapkan" mati tanpa penjelasan.
                        showModeToggle = false,
                        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// Petunjuk atau rentang tanggal yang sudah dipilih, di atas kalender.
private fun teksRentang(mulai: LocalDate?, selesai: LocalDate?): String = when {
    mulai == null -> "Ketuk tanggal mulai, lalu tanggal selesai"
    selesai == null -> "${judulPeriode(PeriodeRekap.Rentang(mulai, mulai))} - ..."
    else -> judulPeriode(PeriodeRekap.Rentang(mulai, selesai))
}

// Tanggal setelah hari ini tidak bisa dipilih.
@OptIn(ExperimentalMaterial3Api::class)
private class SampaiHariIni(private val hariIni: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean = tanggalDariPemilih(utcTimeMillis) <= hariIni
    override fun isSelectableYear(year: Int): Boolean = year <= hariIni.year
}

// Paksa kalender berbahasa Indonesia walau bahasa HP berbeda.
@Composable
private fun BahasaIndonesia(content: @Composable () -> Unit) {
    val konfigurasiAsli = LocalConfiguration.current
    val context = LocalContext.current
    val konfigurasi = remember(konfigurasiAsli) {
        Configuration(konfigurasiAsli).apply { setLocale(LocaleIndonesia) }
    }
    val contextIndonesia = remember(context, konfigurasi) { context.createConfigurationContext(konfigurasi) }
    CompositionLocalProvider(
        LocalConfiguration provides konfigurasi,
        LocalContext provides contextIndonesia,
        content = content,
    )
}
