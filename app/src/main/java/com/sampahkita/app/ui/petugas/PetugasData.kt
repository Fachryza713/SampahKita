package com.sampahkita.app.ui.petugas

import androidx.compose.runtime.Immutable
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.repository.totalSatuan
import java.time.LocalDate

/** Pengajuan pencairan yang menunggu validasi, siap ditampilkan. */
@Immutable
data class PengajuanItem(
    val transaksi: Transaksi,
    val namaNasabah: String,
    val namaBank: String,
)

/** Statistik setoran di satu unit pada satu hari. */
@Immutable
data class StatHarian(
    val jumlahSetoran: Int = 0,
    /** Hanya item KG. */
    val totalKg: Double = 0.0,
    val totalRupiah: Long = 0,
    /** Hanya item LITER. */
    val totalLiter: Double = 0.0,
)

// Saring pencairan yang masih menunggu, lalu lengkapi dengan nama nasabah dan Bank Sampah.
fun pengajuanMenunggu(
    transaksi: List<Transaksi>,
    banks: List<BankSampah>,
): List<PengajuanItem> =
    transaksi
        .filter { it.jenis == JenisTransaksi.PENCAIRAN && it.status == StatusTransaksi.MENUNGGU_VALIDASI }
        .sortedBy { it.tanggal } // yang paling lama menunggu di atas
        .map { t ->
            PengajuanItem(
                transaksi = t,
                namaNasabah = t.nasabahNama.ifBlank { "Nasabah" },
                namaBank = banks.firstOrNull { it.id == t.bankSampahId }?.nama ?: "-",
            )
        }

// Hitung jumlah setoran, kg, liter, dan rupiah di satu Bank Sampah pada satu hari.
fun statHarian(transaksi: List<Transaksi>, bankSampahId: String?, tanggal: LocalDate): StatHarian {
    val setoran = transaksi.filter {
        it.jenis == JenisTransaksi.SETOR &&
            it.status == StatusTransaksi.BERHASIL &&
            it.bankSampahId == bankSampahId &&
            it.tanggal.startsWith(tanggal.toString())
    }
    val items = setoran.flatMap { it.rincian }
    return StatHarian(
        jumlahSetoran = setoran.size,
        totalKg = totalSatuan(items, SatuanSampah.KG),
        totalRupiah = setoran.sumOf { it.nominal },
        totalLiter = totalSatuan(items, SatuanSampah.LITER),
    )
}
