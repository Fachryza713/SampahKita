package com.sampahkita.app.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Hari operasional. Nama enum = kunci `jamOperasional` di Firestore dan di tools/seed-petugas/bank-sampah.json. */
enum class HariOperasional(val hari: DayOfWeek, val label: String) {
    SENIN(DayOfWeek.MONDAY, "Senin"),
    SELASA(DayOfWeek.TUESDAY, "Selasa"),
    RABU(DayOfWeek.WEDNESDAY, "Rabu"),
    KAMIS(DayOfWeek.THURSDAY, "Kamis"),
    JUMAT(DayOfWeek.FRIDAY, "Jumat"),
    SABTU(DayOfWeek.SATURDAY, "Sabtu"),
    MINGGU(DayOfWeek.SUNDAY, "Minggu"),
    ;

    // Ubah hari dari kalender Java ke [HariOperasional].
    companion object {
        fun dari(hari: DayOfWeek): HariOperasional = entries.first { it.hari == hari }
    }
}

/** Jam operasional satu hari: [buka] termasuk, [tutup] tidak (tutup 15.00 = 15.00 sudah tutup). */
data class JamBukaTutup(val buka: LocalTime, val tutup: LocalTime)

// Data satu Bank Sampah: nama, alamat, titik peta, jarak, dan jadwal buka.
data class BankSampah(
    val id: String,
    val nama: String,
    val alamat: String,
    val lat: Double,
    val lng: Double,
    /** Jarak dari lokasi HP; null jika izin lokasi ditolak atau lokasi belum tersedia. */
    val jarakKm: Double? = null,
    /** Jadwal per hari. Hari yang tidak ada di map = tutup sepanjang hari. */
    val jamOperasional: Map<HariOperasional, JamBukaTutup> = emptyMap(),
    /** true = jam belum dipastikan ke pengelola, ditampilkan "Jam operasional perkiraan". */
    val jamPerkiraan: Boolean = false,
    /** Saklar "Tutup hari ini" dari petugas. Hanya berlaku pada [tutupTanggal], lihat [tutupPada]. */
    val tutupHariIni: Boolean = false,
    val tutupTanggal: LocalDate? = null,
    /** null = tidak ada nomor kontak (baris Kontak disembunyikan). */
    val kontak: String? = null,
)

/** true jika saklar "Tutup hari ini" berlaku pada [tanggal]; esok harinya otomatis tidak berlaku lagi. */
fun BankSampah.tutupPada(tanggal: LocalDate): Boolean = tutupHariIni && tutupTanggal == tanggal
