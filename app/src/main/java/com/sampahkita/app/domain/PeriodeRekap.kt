package com.sampahkita.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** Batas rentang tanggal, kedua ujungnya dihitung (366 = satu tahun kabisat penuh). */
const val MAKS_HARI_RENTANG = 366L

/** Periode rekap; [mulai] dan [selesai] sama-sama dihitung penuh. */
sealed interface PeriodeRekap {
    val mulai: LocalDate
    val selesai: LocalDate

    // Satu bulan penuh: tanggal 1 sampai akhir bulan.
    data class Bulanan(val bulan: YearMonth) : PeriodeRekap {
        override val mulai: LocalDate get() = bulan.atDay(1)
        override val selesai: LocalDate get() = bulan.atEndOfMonth()
    }

    // Rentang tanggal pilihan pengguna; tanggal awal dan akhir ikut dihitung.
    data class Rentang(override val mulai: LocalDate, override val selesai: LocalDate) : PeriodeRekap
}

/** Batas query: [mulai] ikut dihitung, [sebelum] tidak. */
data class BatasWaktu(val mulai: Instant, val sebelum: Instant)

/** Pukul 00.00 tanggal [mulai] sampai sebelum pukul 00.00 sehari setelah [selesai], di [zona] HP. */
fun batasWaktu(mulai: LocalDate, selesai: LocalDate, zona: ZoneId): BatasWaktu = BatasWaktu(
    mulai = mulai.atStartOfDay(zona).toInstant(),
    sebelum = selesai.plusDays(1).atStartOfDay(zona).toInstant(),
)

/** true jika urut dan tidak lebih dari [MAKS_HARI_RENTANG] hari. */
fun rentangValid(mulai: LocalDate, selesai: LocalDate): Boolean =
    ChronoUnit.DAYS.between(mulai, selesai) + 1 in 1..MAKS_HARI_RENTANG

/** Milidetik dari DateRangePicker (pukul 00.00 UTC) → tanggal yang dipilih, apa pun zona waktu HP. */
fun tanggalDariPemilih(milidetikUtc: Long): LocalDate =
    Instant.ofEpochMilli(milidetikUtc).atZone(ZoneOffset.UTC).toLocalDate()

/** Kebalikan [tanggalDariPemilih]. */
fun LocalDate.kePemilih(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
