package com.sampahkita.app.ui.notifikasi

import androidx.compose.runtime.Immutable
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.ui.common.LocaleIndonesia
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val FORMAT_TANGGAL: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", LocaleIndonesia)

// Judul kelompok di daftar notifikasi.
enum class KelompokWaktu(val label: String) {
    HARI_INI("Hari ini"),
    KEMARIN("Kemarin"),
    LEBIH_LAMA("Lebih lama"),
}

// Satu kelompok waktu dan isinya.
@Immutable
data class KelompokNotifikasi(val waktu: KelompokWaktu, val notifikasi: List<Notifikasi>)

/** [dibuat] berformat "yyyy-MM-dd HH:mm"; tanggal di masa depan (jam HP meleset) dianggap hari ini. */
fun kelompokWaktu(dibuat: String, hariIni: LocalDate): KelompokWaktu {
    val tanggal = runCatching { LocalDate.parse(dibuat.take(10)) }.getOrNull() ?: return KelompokWaktu.LEBIH_LAMA
    return when {
        !tanggal.isBefore(hariIni) -> KelompokWaktu.HARI_INI
        tanggal == hariIni.minusDays(1) -> KelompokWaktu.KEMARIN
        else -> KelompokWaktu.LEBIH_LAMA
    }
}

/** Terbaru dulu, dikelompokkan Hari ini · Kemarin · Lebih lama (kelompok kosong dilewati). */
fun kelompokkanNotifikasi(notifikasi: List<Notifikasi>, hariIni: LocalDate): List<KelompokNotifikasi> {
    val perKelompok = notifikasi.sortedByDescending { it.dibuat }.groupBy { kelompokWaktu(it.dibuat, hariIni) }
    return KelompokWaktu.entries.mapNotNull { k -> perKelompok[k]?.let { KelompokNotifikasi(k, it) } }
}

/** "Baru saja", "5 menit lalu", "3 jam lalu", "2 hari lalu", lalu tanggal ("18 Nov 2026"). */
fun waktuRelatif(dibuat: String, sekarang: LocalDateTime): String {
    val waktu = runCatching { LocalDateTime.parse(dibuat, FORMAT_WAKTU) }.getOrNull() ?: return dibuat
    val menit = Duration.between(waktu, sekarang).toMinutes()
    return when {
        menit < 1 -> "Baru saja"
        menit < 60 -> "$menit menit lalu"
        menit < 24 * 60 -> "${menit / 60} jam lalu"
        menit < 7 * 24 * 60 -> "${menit / (24 * 60)} hari lalu"
        else -> waktu.format(FORMAT_TANGGAL)
    }
}

/** Teks badge lonceng: null jika 0 (badge disembunyikan), "9+" jika lebih dari 9. */
fun teksBadge(jumlahBelumDibaca: Int): String? = when {
    jumlahBelumDibaca <= 0 -> null
    jumlahBelumDibaca > 9 -> "9+"
    else -> jumlahBelumDibaca.toString()
}

/** Halaman yang dibuka saat notifikasi diketuk. */
sealed interface TujuanNotifikasi {
    /** Detail di Buku Tabungan: menurut id transaksi, atau setoran menurut tiket asalnya. */
    data class DetailTransaksi(val transaksiId: String? = null, val tiketId: String? = null) : TujuanNotifikasi

    /** Halaman tiket setor. */
    data object Tiket : TujuanNotifikasi

    /** Petugas: daftar pengajuan pencairan. */
    data object ValidasiPencairan : TujuanNotifikasi
}

/**
 * Tujuan menurut tipe + refId. refId SETOR = id tiket, PENCAIRAN = id transaksi.
 * null = tidak ada halaman terkait (mis. INFO); notifikasi cukup ditandai dibaca.
 */
fun tujuanNotifikasi(n: Notifikasi, role: Role): TujuanNotifikasi? = when (role) {
    Role.PETUGAS -> if (n.tipe == TipeNotifikasi.PENCAIRAN) TujuanNotifikasi.ValidasiPencairan else null
    Role.NASABAH -> when (n.tipe) {
        TipeNotifikasi.SETOR -> TujuanNotifikasi.DetailTransaksi(tiketId = n.refId)
        TipeNotifikasi.PENCAIRAN -> TujuanNotifikasi.DetailTransaksi(transaksiId = n.refId)
        TipeNotifikasi.TIKET -> TujuanNotifikasi.Tiket
        TipeNotifikasi.INFO -> null
    }
}
