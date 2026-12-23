package com.sampahkita.app.ui.petugas.laporan

import androidx.compose.runtime.Immutable
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.bulatkanKg
import com.sampahkita.app.ui.common.formatAngkaKg
import com.sampahkita.app.ui.common.formatBulan
import com.sampahkita.app.ui.common.formatKg
import com.sampahkita.app.ui.common.formatRupiah
import java.time.YearMonth
import kotlin.math.roundToLong

@Immutable
data class RekapKategori(
    val kategoriId: String,
    val nama: String,
    val hargaPerKg: Long,
    val totalKg: Double,
    val totalRupiah: Long,
)

@Immutable
data class RekapWarga(
    val userId: String,
    val nama: String,
    val jumlahSetoran: Int,
    val totalKgBulan: Double,
    val totalSetorBulan: Long,
    val totalPencairanBulan: Long,
    val saldoSaatIni: Long,
)

@Immutable
data class LaporanBulanan(
    val bulan: YearMonth,
    val namaUnit: String,
    val alamatUnit: String,
    val jumlahSetoran: Int,
    val jumlahWargaAktif: Int,
    val totalWarga: Int,
    val totalKg: Double,
    val totalSetor: Long,
    val totalPencairan: Long,
    val totalSaldoWarga: Long,
    val perKategori: List<RekapKategori>,
    val perWarga: List<RekapWarga>,
)

/** Susun rekap laporan bulanan unit Bank Sampah dari transaksi berhasil pada [bulan]. */
fun hitungLaporanBulanan(
    bulan: YearMonth,
    unit: BankSampah?,
    nasabah: List<User>,
    kategori: List<KategoriSampah>,
    transaksiBulan: List<Transaksi>,
): LaporanBulanan {
    val berhasil = transaksiBulan.filter { it.status == StatusTransaksi.BERHASIL }
    val setoran = berhasil.filter { it.jenis == JenisTransaksi.SETOR }
    val pencairan = berhasil.filter { it.jenis == JenisTransaksi.PENCAIRAN }

    val beratPerKategori = mutableMapOf<String, Double>()
    setoran.forEach { t ->
        t.rincian.forEach { item ->
            val kg = item.beratAktualKg ?: item.perkiraanKg
            beratPerKategori[item.kategoriId] = (beratPerKategori[item.kategoriId] ?: 0.0) + kg
        }
    }

    val perKategori = kategori.map { kat ->
        val totalKgKat = bulatkanKg(beratPerKategori[kat.id] ?: 0.0)
        RekapKategori(
            kategoriId = kat.id,
            nama = kat.nama,
            hargaPerKg = kat.hargaPerKg,
            totalKg = totalKgKat,
            totalRupiah = (totalKgKat * kat.hargaPerKg).roundToLong(),
        )
    }

    val setorPerWarga = setoran.groupBy { it.nasabahId }
    val cairPerWarga = pencairan.groupBy { it.nasabahId }

    val perWarga = nasabah.map { user ->
        val setorUser = setorPerWarga[user.id].orEmpty()
        val cairUser = cairPerWarga[user.id].orEmpty()
        val kgUser = bulatkanKg(
            setorUser.sumOf { t -> t.rincian.sumOf { it.beratAktualKg ?: it.perkiraanKg } },
        )
        RekapWarga(
            userId = user.id,
            nama = user.nama,
            jumlahSetoran = setorUser.size,
            totalKgBulan = kgUser,
            totalSetorBulan = setorUser.sumOf { it.nominal },
            totalPencairanBulan = cairUser.sumOf { it.nominal },
            saldoSaatIni = user.saldo,
        )
    }.sortedWith(
        compareByDescending<RekapWarga> { it.totalSetorBulan }
            .thenByDescending { it.saldoSaatIni }
            .thenBy { it.nama },
    )

    val totalKg = bulatkanKg(setoran.sumOf { t -> t.rincian.sumOf { it.beratAktualKg ?: it.perkiraanKg } })

    return LaporanBulanan(
        bulan = bulan,
        namaUnit = unit?.nama ?: "Unit Bank Sampah",
        alamatUnit = unit?.alamat.orEmpty(),
        jumlahSetoran = setoran.size,
        jumlahWargaAktif = perWarga.count { it.jumlahSetoran > 0 },
        totalWarga = nasabah.size,
        totalKg = totalKg,
        totalSetor = setoran.sumOf { it.nominal },
        totalPencairan = pencairan.sumOf { it.nominal },
        totalSaldoWarga = nasabah.sumOf { it.saldo },
        perKategori = perKategori,
        perWarga = perWarga,
    )
}

/** Teks laporan bulanan siap tempel untuk diumumkan ke warga (grup WA RT/RW atau papan info). */
fun formatPengumumanBulanan(laporan: LaporanBulanan): String = buildString {
    appendLine("LAPORAN BULANAN BANK SAMPAH")
    appendLine(laporan.namaUnit)
    if (laporan.alamatUnit.isNotBlank()) appendLine(laporan.alamatUnit)
    appendLine("Periode: ${formatBulan(laporan.bulan)}")
    appendLine("================================")
    appendLine("RINGKASAN BULAN INI")
    appendLine("- Jumlah setoran : ${laporan.jumlahSetoran}x (${laporan.jumlahWargaAktif}/${laporan.totalWarga} warga aktif)")
    appendLine("- Total berat    : ${formatKg(laporan.totalKg)}")
    appendLine("- Nilai setoran  : ${formatRupiah(laporan.totalSetor)}")
    appendLine("- Pencairan      : ${formatRupiah(laporan.totalPencairan)}")
    appendLine("- Total saldo    : ${formatRupiah(laporan.totalSaldoWarga)}")
    appendLine()
    appendLine("HARGA & REKAP JENIS SAMPAH")
    laporan.perKategori.forEach { k ->
        appendLine("- ${k.nama} (${formatRupiah(k.hargaPerKg)}/kg): ${formatKg(k.totalKg)} = ${formatRupiah(k.totalRupiah)}")
    }
    appendLine()
    appendLine("REKAP SETORAN & SALDO WARGA")
    laporan.perWarga.forEachIndexed { idx, w ->
        val setoranInfo = if (w.jumlahSetoran > 0) {
            "Setor ${formatKg(w.totalKgBulan)} (${formatRupiah(w.totalSetorBulan)})"
        } else {
            "Belum setor bulan ini"
        }
        val cairInfo = if (w.totalPencairanBulan > 0) " | Cair ${formatRupiah(w.totalPencairanBulan)}" else ""
        appendLine("${idx + 1}. ${w.nama}")
        appendLine("   $setoranInfo$cairInfo | Saldo: ${formatRupiah(w.saldoSaatIni)}")
    }
}.trimEnd()

/** Ekspor laporan bulanan sebagai CSV ber-BOM UTF-8 agar rapi saat dibuka di Excel/Sheets. */
fun formatCsvLaporanBulanan(laporan: LaporanBulanan): String = buildString {
    append('\uFEFF')
    appendLine("LAPORAN BULANAN BANK SAMPAH")
    appendLine("Unit,${escapeCsv(laporan.namaUnit)}")
    appendLine("Periode,${escapeCsv(formatBulan(laporan.bulan))}")
    appendLine()
    appendLine("REKAP PER JENIS SAMPAH")
    appendLine("Jenis Sampah,Harga/kg (Rp),Total Berat (kg),Total Nilai (Rp)")
    laporan.perKategori.forEach { k ->
        appendLine("${escapeCsv(k.nama)},${k.hargaPerKg},${formatAngkaCsv(k.totalKg)},${k.totalRupiah}")
    }
    appendLine()
    appendLine("REKAP PER WARGA")
    appendLine("No,Nama Warga,Jumlah Setor,Berat Bulan Ini (kg),Setoran Bulan Ini (Rp),Pencairan Bulan Ini (Rp),Saldo Otomatis (Rp)")
    laporan.perWarga.forEachIndexed { idx, w ->
        appendLine(
            "${idx + 1},${escapeCsv(w.nama)},${w.jumlahSetoran},${formatAngkaCsv(w.totalKgBulan)},${w.totalSetorBulan},${w.totalPencairanBulan},${w.saldoSaatIni}",
        )
    }
    appendLine(
        "TOTAL,,${laporan.jumlahSetoran},${formatAngkaCsv(laporan.totalKg)},${laporan.totalSetor},${laporan.totalPencairan},${laporan.totalSaldoWarga}",
    )
}

private fun formatAngkaCsv(kg: Double): String = formatAngkaKg(kg).replace(',', '.')

private fun escapeCsv(nilai: String): String =
    if (nilai.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        '"' + nilai.replace("\"", "\"\"") + '"'
    } else {
        nilai
    }
