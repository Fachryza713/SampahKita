package com.sampahkita.app.ui.petugas.rekap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.domain.RekapNasabah
import com.sampahkita.app.domain.RekapSetoran
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTotal
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.rekap.DonatKecil
import com.sampahkita.app.ui.rekap.GrafikRekap
import com.sampahkita.app.ui.rekap.IkonTetes
import com.sampahkita.app.ui.rekap.KerangkaRekap
import com.sampahkita.app.ui.rekap.KotakWarna
import com.sampahkita.app.ui.rekap.RekapViewModel
import com.sampahkita.app.ui.rekap.RingkasanRekap
import com.sampahkita.app.ui.rekap.bagianDonat
import com.sampahkita.app.ui.rekap.judulPeriode
import com.sampahkita.app.ui.rekap.namaKategori
import com.sampahkita.app.ui.theme.warnaKategori

/** Petugas: rekap setoran di unitnya, lalu per nasabah. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RekapPetugasScreen(
    onKembali: () -> Unit,
    viewModel: RekapViewModel = viewModel(factory = RekapViewModel.factory(Role.PETUGAS)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var idTerbuka by rememberSaveable { mutableStateOf<String?>(null) }
    val kunci = state.pilihan.aktif.toString()

    KerangkaRekap(Screen.RekapPetugas.judul, state, viewModel, onKembali) { isi ->
        item(contentType = "ringkasan") {
            RingkasanRekap(
                "Nasabah" to "${isi.nasabah.size} orang",
                "Setoran" to "${isi.rekap.jumlahSetoran} kali",
                "Total rupiah" to formatRupiah(isi.rekap.totalRupiah),
            )
        }
        item(contentType = "grafik") { GrafikRekap(isi.rekap, isi.kategori, kunci) }
        item(contentType = "judul") {
            Text(
                text = "Per nasabah",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
        }
        items(isi.nasabah, key = { it.userId }, contentType = { "nasabah" }) { n ->
            BarisNasabah(n, isi.kategori, onClick = { idTerbuka = n.userId })
        }
    }

    // Tertutup sendiri jika nasabahnya tidak ada lagi di data periode ini.
    val isi = state.isi.dataOrNull()
    val terbuka = isi?.nasabah?.firstOrNull { it.userId == idTerbuka }
    if (isi != null && terbuka != null) {
        ModalBottomSheet(
            onDismissRequest = { idTerbuka = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            DetailNasabah(terbuka, isi.kategori, judulPeriode(state.pilihan.aktif), kunci)
        }
    }
}

// Satu nasabah di daftar rekap: donat kecil, nama, dan total sampahnya.
@Composable
private fun BarisNasabah(nasabah: RekapNasabah, kategori: List<KategoriSampah>, onClick: () -> Unit) {
    val rekap = nasabah.rekap
    Kartu(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 64.dp).padding(12.dp),
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                val bagian = bagianDonat(rekap, kategori)
                if (bagian.isNotEmpty()) {
                    DonatKecil(bagian, rekap.totalKg)
                } else {
                    // Hanya setor minyak: tidak ada donat karena satuannya liter.
                    rekap.kategoriLiter.firstOrNull()?.let { IkonTetes(it.kategoriId, Modifier.size(28.dp)) }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = nasabah.nama,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatTotal(rekap.totalKg, rekap.totalLiter),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Isi panel rekap satu nasabah: grafik dan rupiah per jenis.
@Composable
private fun DetailNasabah(nasabah: RekapNasabah, kategori: List<KategoriSampah>, periode: String, kunci: String) {
    val rekap = nasabah.rekap
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        Column {
            Text(
                text = nasabah.nama,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "$periode · ${rekap.jumlahSetoran} setoran",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        GrafikRekap(rekap, kategori, kunci = "$kunci/${nasabah.userId}")
        RupiahPerJenis(rekap, kategori)
    }
}

// Daftar rupiah tiap jenis sampah dan totalnya.
@Composable
private fun RupiahPerJenis(rekap: RekapSetoran, kategori: List<KategoriSampah>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(
            text = "Rupiah per jenis",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        rekap.kategori.forEach { k ->
            BarisRupiah(namaKategori(kategori, k.kategoriId), k.rupiah) {
                KotakWarna(warnaKategori(k.kategoriId))
                Spacer(Modifier.width(8.dp))
            }
        }
        HorizontalDivider()
        BarisRupiah("Total", rekap.totalRupiah, tebal = true)
    }
}

// Satu baris label dan rupiah.
@Composable
private fun BarisRupiah(label: String, rupiah: Long, tebal: Boolean = false, awalan: @Composable () -> Unit = {}) {
    val berat = if (tebal) FontWeight.Bold else null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        awalan()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = berat,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatRupiah(rupiah),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = berat,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
