package com.sampahkita.app.ui.common

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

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

/** 12.4 → "12,4 kg". */
fun formatKg(kg: Double): String = String.format(LocaleIndonesia, "%.1f kg", kg)

private val tanggalPanjang = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", LocaleIndonesia)

/** → "Jumat, 20 November 2026". */
fun formatTanggalPanjang(tanggal: LocalDate = LocalDate.now()): String = tanggal.format(tanggalPanjang)

/** 1.5 → "1,5", 2.0 → "2" (tanpa satuan, untuk kolom input). */
fun formatAngkaKg(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else String.format(LocaleIndonesia, "%.1f", kg)

/** 2.4 → "2,4 km". Jarak yang belum diketahui (lokasi HP tidak ada) tidak ditampilkan sama sekali. */
fun formatJarak(km: Double): String = formatKg(km).removeSuffix("kg") + "km"

private val bulanTahun = DateTimeFormatter.ofPattern("MMMM yyyy", LocaleIndonesia)

/** "2026-12" → "Desember 2026". */
fun formatBulan(bulan: YearMonth): String = bulan.format(bulanTahun)

/** "2026-11-18 10:15" → "18 Nov 2026 · 10:15". */
fun formatTanggal(tanggal: String): String =
    runCatching { LocalDateTime.parse(tanggal, tanggalInput).format(tanggalOutput) }
        .getOrDefault(tanggal)
