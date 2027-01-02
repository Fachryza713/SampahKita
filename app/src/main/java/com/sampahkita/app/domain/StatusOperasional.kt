package com.sampahkita.app.domain

import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.JamBukaTutup
import com.sampahkita.app.data.model.tutupPada
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

// Tiga status Bank Sampah; warnanya hijau, kuning, dan merah di aplikasi.
enum class StatusBuka { BUKA, TUTUP_SEBENTAR_LAGI, TUTUP }

/**
 * @param keterangan "Tutup pukul 15.00" saat buka, "Buka Minggu pukul 09.00" saat tutup;
 *   null jika bank tidak punya jadwal buka sama sekali.
 */
data class StatusOperasional(val status: StatusBuka, val keterangan: String?) {
    /** "Tutup sebentar lagi" masih dihitung buka (filter "Buka Sekarang"). */
    val isBuka: Boolean get() = status != StatusBuka.TUTUP
}

/** Batas "Tutup sebentar lagi": sisa waktu sampai jam tutup kurang dari atau sama dengan ini. */
val BATAS_TUTUP_SEBENTAR_LAGI: Duration = Duration.ofMinutes(30)

private val FORMAT_JAM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm")

/** 15:00 → "15.00". */
fun formatJam(jam: LocalTime): String = jam.format(FORMAT_JAM)

/** 08:00–15:00 → "08.00–15.00". */
fun JamBukaTutup.teks(): String = "${formatJam(buka)}–${formatJam(tutup)}"

/** Jam tutup harus setelah jam buka; jadwal yang melewati tengah malam tidak didukung. */
private fun JamBukaTutup.valid(): Boolean = tutup.isAfter(buka)

/**
 * Status buka/tutup [bank] pada [sekarang] (pakai jam dan zona waktu HP). Fungsi murni.
 *
 * - Saklar "Tutup hari ini" yang berlaku → TUTUP, keterangan = jadwal buka berikutnya mulai besok.
 * - Dalam jam operasional → BUKA, atau TUTUP_SEBENTAR_LAGI jika sisa ≤ 30 menit.
 * - Selain itu TUTUP, keterangan = jadwal buka berikutnya (hari ini atau 7 hari ke depan).
 */
fun statusOperasional(bank: BankSampah, sekarang: ZonedDateTime): StatusOperasional {
    val waktu = sekarang.toLocalTime()
    val tutupManual = bank.tutupPada(sekarang.toLocalDate())
    val jamHariIni = bank.jamOperasional[HariOperasional.dari(sekarang.dayOfWeek)]?.takeIf { it.valid() }

    if (!tutupManual && jamHariIni != null) {
        if (!waktu.isBefore(jamHariIni.buka) && waktu.isBefore(jamHariIni.tutup)) {
            val sisa = Duration.between(waktu, jamHariIni.tutup)
            val status = if (sisa <= BATAS_TUTUP_SEBENTAR_LAGI) StatusBuka.TUTUP_SEBENTAR_LAGI else StatusBuka.BUKA
            return StatusOperasional(status, "Tutup pukul ${formatJam(jamHariIni.tutup)}")
        }
        if (waktu.isBefore(jamHariIni.buka)) {
            return StatusOperasional(StatusBuka.TUTUP, "Buka pukul ${formatJam(jamHariIni.buka)}")
        }
    }

    // Cari hari buka berikutnya; i = 7 berarti hari yang sama minggu depan.
    for (i in 1L..7L) {
        val hari = HariOperasional.dari(sekarang.dayOfWeek.plus(i))
        val jam = bank.jamOperasional[hari]?.takeIf { it.valid() } ?: continue
        return StatusOperasional(StatusBuka.TUTUP, "Buka ${hari.label} pukul ${formatJam(jam.buka)}")
    }
    return StatusOperasional(StatusBuka.TUTUP, null)
}

/** Jadwal Senin–Minggu untuk detail bank; null = tutup pada hari itu. */
fun BankSampah.jadwalMingguan(): List<Pair<HariOperasional, JamBukaTutup?>> =
    HariOperasional.entries.map { it to jamOperasional[it]?.takeIf { jam -> jam.valid() } }
