package com.sampahkita.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodeRekapTest {

    private val wib = ZoneId.of("Asia/Jakarta")

    private fun PeriodeRekap.memuat(waktu: String): Boolean {
        val saat = LocalDateTime.parse(waktu).atZone(wib).toInstant()
        val batas = batasWaktu(mulai, selesai, wib)
        return !saat.isBefore(batas.mulai) && saat.isBefore(batas.sebelum)
    }

    @Test
    fun bulanDihitungDariAwalSampaiAkhirBulan() {
        val desember = PeriodeRekap.Bulanan(YearMonth.of(2026, 12))
        assertFalse(desember.memuat("2026-11-30T23:59:59"))
        assertTrue(desember.memuat("2026-12-01T00:00:00"))
        assertTrue(desember.memuat("2026-12-31T23:59:59"))
        assertFalse(desember.memuat("2027-01-01T00:00:00"))
    }

    /** Pukul 00.00 WIB = 17.00 UTC sehari sebelumnya. */
    @Test
    fun batasMemakaiZonaWaktuHp() {
        val batas = batasWaktu(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), wib)
        assertEquals(Instant.parse("2026-11-30T17:00:00Z"), batas.mulai)
        assertEquals(Instant.parse("2026-12-31T17:00:00Z"), batas.sebelum)
    }

    @Test
    fun februariTahunKabisat() {
        val kabisat = PeriodeRekap.Bulanan(YearMonth.of(2028, 2))
        assertEquals(LocalDate.of(2028, 2, 29), kabisat.selesai)
        assertTrue(kabisat.memuat("2028-02-29T23:59:59"))
        assertFalse(kabisat.memuat("2028-03-01T00:00:00"))
        assertEquals(LocalDate.of(2027, 2, 28), PeriodeRekap.Bulanan(YearMonth.of(2027, 2)).selesai)
    }

    @Test
    fun rentangMenghitungKeduaUjungnya() {
        val rentang = PeriodeRekap.Rentang(LocalDate.of(2027, 1, 13), LocalDate.of(2027, 2, 9))
        assertFalse(rentang.memuat("2027-01-12T23:59:59"))
        assertTrue(rentang.memuat("2027-01-13T00:00:00"))
        assertTrue(rentang.memuat("2027-02-09T23:59:59"))
        assertFalse(rentang.memuat("2027-02-10T00:00:00"))
    }

    @Test
    fun rentangLebihDari366HariDitolak() {
        val mulai = LocalDate.of(2025, 1, 1)
        assertTrue(rentangValid(mulai, mulai))
        assertTrue(rentangValid(mulai, mulai.plusDays(365))) // 366 hari, kedua ujung dihitung
        assertFalse(rentangValid(mulai, mulai.plusDays(366)))
        assertFalse(rentangValid(mulai, mulai.minusDays(1)))
    }

    /** DateRangePicker memberi pukul 00.00 UTC; zona HP tidak boleh menggeser tanggalnya. */
    @Test
    fun tanggalPemilihDibacaSebagaiUtc() {
        val tanggal = LocalDate.of(2027, 1, 13)
        val ms = tanggal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(tanggal, tanggalDariPemilih(ms))
        assertEquals(ms, tanggal.kePemilih())
    }
}
