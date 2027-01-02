package com.sampahkita.app.ui.rekap

import androidx.lifecycle.SavedStateHandle
import com.sampahkita.app.domain.PeriodeRekap
import com.sampahkita.app.domain.rentangValid
import com.sampahkita.app.ui.common.LocaleIndonesia
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Dua cara memilih periode rekap.
enum class ModePeriode(val label: String) {
    BULANAN("Bulanan"),
    RENTANG("Pilih tanggal"),
}

/** Bulan dan rentang terakhir sama-sama diingat, supaya berpindah mode tidak menghapus pilihan. */
data class PilihanPeriode(
    val mode: ModePeriode,
    val bulan: YearMonth,
    val rentang: PeriodeRekap.Rentang? = null,
) {
    val aktif: PeriodeRekap
        get() = rentang?.takeIf { mode == ModePeriode.RENTANG } ?: PeriodeRekap.Bulanan(bulan)
}

/** Pilihan periode layar rekap; tersimpan di [handle] sehingga bertahan saat rotasi. */
class PengaturPeriode(
    private val handle: SavedStateHandle,
    private val hariIni: () -> LocalDate,
) {
    private val _pilihan = MutableStateFlow(baca())
    val pilihan: StateFlow<PilihanPeriode> = _pilihan.asStateFlow()

    // Panah bulan: -1 mundur, 1 maju.
    fun geserBulan(jumlah: Long) = pilihBulan(_pilihan.value.bulan.plusMonths(jumlah))

    /** Bulan yang belum terjadi diabaikan. */
    fun pilihBulan(bulan: YearMonth) {
        if (bulan > YearMonth.from(hariIni())) return
        simpan(_pilihan.value.copy(mode = ModePeriode.BULANAN, bulan = bulan))
    }

    // Pindah ke mode bulanan dengan bulan terakhir yang dipilih.
    fun pakaiBulanan() = simpan(_pilihan.value.copy(mode = ModePeriode.BULANAN))

    /** @return false jika belum pernah ada rentang yang diterapkan (pemilih tanggal perlu dibuka). */
    fun pakaiRentangTersimpan(): Boolean {
        if (_pilihan.value.rentang == null) return false
        simpan(_pilihan.value.copy(mode = ModePeriode.RENTANG))
        return true
    }

    /** Rentang yang terlalu panjang atau melewati hari ini diabaikan. */
    fun terapkanRentang(mulai: LocalDate, selesai: LocalDate) {
        if (!rentangValid(mulai, selesai) || selesai > hariIni()) return
        simpan(_pilihan.value.copy(mode = ModePeriode.RENTANG, rentang = PeriodeRekap.Rentang(mulai, selesai)))
    }

    // Simpan pilihan supaya tetap sama saat layar diputar.
    private fun simpan(baru: PilihanPeriode) {
        handle[KUNCI_MODE] = baru.mode.name
        handle[KUNCI_BULAN] = baru.bulan.toString()
        handle[KUNCI_MULAI] = baru.rentang?.mulai?.toString()
        handle[KUNCI_SELESAI] = baru.rentang?.selesai?.toString()
        _pilihan.value = baru
    }

    // Baca pilihan tersimpan; jika belum ada, pakai bulan ini.
    private fun baca(): PilihanPeriode {
        val mulai = handle.get<String>(KUNCI_MULAI)
        val selesai = handle.get<String>(KUNCI_SELESAI)
        return PilihanPeriode(
            mode = ModePeriode.entries.firstOrNull { it.name == handle.get<String>(KUNCI_MODE) } ?: ModePeriode.BULANAN,
            bulan = handle.get<String>(KUNCI_BULAN)?.let(YearMonth::parse) ?: YearMonth.from(hariIni()),
            rentang = if (mulai == null || selesai == null) {
                null
            } else {
                PeriodeRekap.Rentang(LocalDate.parse(mulai), LocalDate.parse(selesai))
            },
        )
    }

    // Nama kunci penyimpanan pilihan periode.
    private companion object {
        const val KUNCI_MODE = "periodeMode"
        const val KUNCI_BULAN = "periodeBulan"
        const val KUNCI_MULAI = "periodeMulai"
        const val KUNCI_SELESAI = "periodeSelesai"
    }
}

// Format tanggal berbahasa Indonesia untuk judul periode.
private val FORMAT_BULAN = DateTimeFormatter.ofPattern("MMMM yyyy", LocaleIndonesia)
private val FORMAT_TANGGAL = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleIndonesia)
private val FORMAT_TANPA_TAHUN = DateTimeFormatter.ofPattern("d MMMM", LocaleIndonesia)

/** "Desember 2026", "13 Januari - 9 Februari 2027", atau dengan tahun di keduanya jika berbeda. */
fun judulPeriode(periode: PeriodeRekap): String = when (periode) {
    is PeriodeRekap.Bulanan -> periode.bulan.format(FORMAT_BULAN)
    is PeriodeRekap.Rentang -> {
        val (mulai, selesai) = periode
        when {
            mulai == selesai -> mulai.format(FORMAT_TANGGAL)
            mulai.year == selesai.year -> "${mulai.format(FORMAT_TANPA_TAHUN)} - ${selesai.format(FORMAT_TANGGAL)}"
            else -> "${mulai.format(FORMAT_TANGGAL)} - ${selesai.format(FORMAT_TANGGAL)}"
        }
    }
}
