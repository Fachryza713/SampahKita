package com.sampahkita.app.domain

import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.repository.bulatkanJumlah
import com.sampahkita.app.data.repository.totalSatuan

/** Total satu kategori pada satu periode; [jumlah] dalam [satuan]. */
data class RekapKategori(
    val kategoriId: String,
    val satuan: SatuanSampah,
    val jumlah: Double,
    val rupiah: Long,
)

/** Kg dan liter tidak pernah dijumlahkan. */
data class RekapSetoran(
    val jumlahSetoran: Int = 0,
    /** Hanya item KG. */
    val totalKg: Double = 0.0,
    /** Hanya item LITER. */
    val totalLiter: Double = 0.0,
    val totalRupiah: Long = 0,
    /** Kategori yang jumlahnya lebih dari 0, urut menurut ID agar posisinya sama di setiap periode. */
    val kategori: List<RekapKategori> = emptyList(),
) {
    val kategoriKg: List<RekapKategori> get() = kategori.filter { it.satuan == SatuanSampah.KG }
    val kategoriLiter: List<RekapKategori> get() = kategori.filter { it.satuan == SatuanSampah.LITER }
    val kosong: Boolean get() = jumlahSetoran == 0
}

// Rekap setoran satu nasabah, untuk daftar di rekap petugas.
data class RekapNasabah(val userId: String, val nama: String, val rekap: RekapSetoran)

// Hanya setoran yang sudah dikonfirmasi petugas yang masuk rekap.
private fun Transaksi.setoranBerhasil() = jenis == JenisTransaksi.SETOR && status == StatusTransaksi.BERHASIL

/** Rekap semua setoran berhasil di [transaksi]; periode sudah disaring oleh query. */
fun hitungRekap(transaksi: List<Transaksi>): RekapSetoran {
    val setoran = transaksi.filter { it.setoranBerhasil() }
    val items = setoran.flatMap { it.rincian }
    return RekapSetoran(
        jumlahSetoran = setoran.size,
        totalKg = totalSatuan(items, SatuanSampah.KG),
        totalLiter = totalSatuan(items, SatuanSampah.LITER),
        totalRupiah = setoran.sumOf { it.nominal },
        kategori = items
            .groupBy { it.kategoriId to it.satuan }
            .map { (kunci, daftar) ->
                RekapKategori(
                    kategoriId = kunci.first,
                    satuan = kunci.second,
                    jumlah = bulatkanJumlah(daftar.sumOf { it.jumlah }),
                    // Rupiah yang dibayarkan saat setoran, bukan harga sekarang. Selalu ditulis saat konfirmasi.
                    rupiah = daftar.sumOf { it.subtotal ?: 0 },
                )
            }
            .filter { it.jumlah > 0.0 }
            .sortedBy { it.kategoriId },
    )
}

/**
 * Rekap per nasabah, dari total kg terbesar lalu total liter. Dikelompokkan menurut userId, bukan
 * nama; nama diambil dari transaksi terbaru sehingga nasabah yang ganti nama tetap satu baris.
 */
fun rekapPerNasabah(transaksi: List<Transaksi>): List<RekapNasabah> =
    transaksi.filter { it.setoranBerhasil() }
        .groupBy { it.nasabahId }
        .map { (userId, daftar) ->
            RekapNasabah(
                userId = userId,
                nama = daftar.sortedBy { it.tanggal }.last().nasabahNama.ifBlank { "Nasabah" },
                rekap = hitungRekap(daftar),
            )
        }
        .sortedWith(
            compareByDescending<RekapNasabah> { it.rekap.totalKg }
                .thenByDescending { it.rekap.totalLiter }
                .thenBy { it.nama },
        )
