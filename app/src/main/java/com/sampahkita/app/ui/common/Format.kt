package com.sampahkita.app.ui.common

import com.sampahkita.app.data.model.SatuanSampah
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

val LocaleIndonesia: Locale = Locale.forLanguageTag("id-ID")

/*
 * Semua formatter dibuat sekali (bukan di setiap rekomposisi). DateTimeFormatter thread-safe;
 * NumberFormat tidak, padahal formatRupiah juga dipanggil dari transaksi Firestore (thread latar),
 * jadi dibuat sekali per thread.
 */
private val angkaFormat: ThreadLocal<NumberFormat> =
    ThreadLocal.withInitial { NumberFormat.getIntegerInstance(LocaleIndonesia) }
private val tanggalInput = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val tanggalOutput = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", LocaleIndonesia)

/** 45500 → "Rp45.500". */
fun formatRupiah(nominal: Long): String = "Rp" + angkaFormat.get()!!.format(nominal)

/** 1.5, KG → "1,5 kg"; 2.0, LITER → "2,0 L". */
fun formatJumlah(jumlah: Double, satuan: SatuanSampah): String =
    String.format(LocaleIndonesia, "%.1f %s", jumlah, satuan.label)

/** 5000, LITER → "Rp5.000/L". */
fun formatHargaSatuan(harga: Long, satuan: SatuanSampah): String = "${formatRupiah(harga)}/${satuan.label}"

/** 11.5, 2.0 → "11,5 kg + 2,0 L". Bagian yang 0 disembunyikan; keduanya 0 → "0,0 kg". */
fun formatTotal(kg: Double, liter: Double): String =
    listOf(kg to SatuanSampah.KG, liter to SatuanSampah.LITER)
        .filter { (jumlah, _) -> jumlah > 0.0 }
        .ifEmpty { listOf(0.0 to SatuanSampah.KG) }
        .joinToString(" + ") { (jumlah, satuan) -> formatJumlah(jumlah, satuan) }

/** 3.8 dari 10.0 → "38%". Bagian kecil yang bukan 0 tampil "<1%", bukan "0%". */
fun formatPersen(bagian: Double, total: Double): String {
    if (total <= 0.0) return "0%"
    val persen = bagian / total * 100
    return if (persen > 0.0 && persen < 1.0) "<1%" else "${persen.roundToInt()}%"
}

private val tanggalPanjang = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", LocaleIndonesia)

/** → "Jumat, 20 November 2026". */
fun formatTanggalPanjang(tanggal: LocalDate = LocalDate.now()): String = tanggal.format(tanggalPanjang)

/** 1.5 → "1,5", 2.0 → "2" (tanpa satuan, untuk kolom input). */
fun formatAngkaJumlah(jumlah: Double): String =
    if (jumlah % 1.0 == 0.0) jumlah.toLong().toString() else String.format(LocaleIndonesia, "%.1f", jumlah)

/** 2.4 → "2,4 km". Jarak yang belum diketahui (lokasi HP tidak ada) tidak ditampilkan sama sekali. */
fun formatJarak(km: Double): String = String.format(LocaleIndonesia, "%.1f km", km)

/** "2026-11-18 10:15" → "18 Nov 2026 · 10:15". */
fun formatTanggal(tanggal: String): String =
    runCatching { LocalDateTime.parse(tanggal, tanggalInput).format(tanggalOutput) }
        .getOrDefault(tanggal)
