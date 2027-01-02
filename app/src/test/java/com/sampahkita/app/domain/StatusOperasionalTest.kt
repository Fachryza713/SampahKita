package com.sampahkita.app.domain

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusOperasionalTest {

    private val wib = ZoneId.of("Asia/Jakarta")

    // 13 Des 2026 = Minggu, 14 Des 2026 = Senin, 19 Des 2026 = Sabtu.
    private fun pada(tanggal: String, jam: String): ZonedDateTime =
        ZonedDateTime.of(LocalDate.parse(tanggal), LocalTime.parse(jam), wib)

    /** Buka Minggu 09.00–11.00 saja. */
    private val candisari = DummyData.bankSampah.first { it.id == "bs-01" }

    /** Buka Senin–Sabtu 09.00–16.00. */
    private val gemahRipah = DummyData.bankSampah.first { it.id == "bs-03" }

    @Test
    fun hariTutupMenunjukJadwalBukaBerikutnya() {
        val s = statusOperasional(candisari, pada("2026-12-14", "10:00")) // Senin
        assertEquals(StatusBuka.TUTUP, s.status)
        assertEquals("Buka Minggu pukul 09.00", s.keterangan)
        assertFalse(s.isBuka)

        val minggu = statusOperasional(gemahRipah, pada("2026-12-13", "10:00"))
        assertEquals(StatusBuka.TUTUP, minggu.status)
        assertEquals("Buka Senin pukul 09.00", minggu.keterangan)
    }

    @Test
    fun sebelumBukaHariIni() {
        val s = statusOperasional(gemahRipah, pada("2026-12-14", "08:59"))
        assertEquals(StatusBuka.TUTUP, s.status)
        assertEquals("Buka pukul 09.00", s.keterangan)
    }

    @Test
    fun tepatJamBukaSudahBuka() {
        val s = statusOperasional(gemahRipah, pada("2026-12-14", "09:00"))
        assertEquals(StatusBuka.BUKA, s.status)
        assertEquals("Tutup pukul 16.00", s.keterangan)
        assertTrue(s.isBuka)
        // Contoh uji di Genymotion: Minggu 10.00 Candisari buka.
        assertEquals(StatusBuka.BUKA, statusOperasional(candisari, pada("2026-12-13", "10:00")).status)
    }

    @Test
    fun tutupSebentarLagiMulai30MenitSebelumTutup() {
        assertEquals(StatusBuka.BUKA, statusOperasional(gemahRipah, pada("2026-12-14", "15:29")).status)
        assertEquals(StatusBuka.TUTUP_SEBENTAR_LAGI, statusOperasional(gemahRipah, pada("2026-12-14", "15:30")).status)
        val s = statusOperasional(gemahRipah, pada("2026-12-14", "15:45"))
        assertEquals(StatusBuka.TUTUP_SEBENTAR_LAGI, s.status)
        assertEquals("Tutup pukul 16.00", s.keterangan)
        assertTrue("tutup sebentar lagi masih terhitung buka", s.isBuka)
    }

    @Test
    fun setelahTutup() {
        val s = statusOperasional(gemahRipah, pada("2026-12-14", "16:00")) // jam tutup tidak termasuk
        assertEquals(StatusBuka.TUTUP, s.status)
        assertEquals("Buka Selasa pukul 09.00", s.keterangan)
        // Sabtu sore → lewati Minggu → Senin.
        assertEquals("Buka Senin pukul 09.00", statusOperasional(gemahRipah, pada("2026-12-19", "17:00")).keterangan)
        // Candisari Minggu setelah 11.00 → Minggu depan.
        assertEquals("Buka Minggu pukul 09.00", statusOperasional(candisari, pada("2026-12-13", "11:00")).keterangan)
    }

    @Test
    fun tutupHariIniHanyaBerlakuPadaTanggalnya() {
        val ditutup = gemahRipah.copy(tutupHariIni = true, tutupTanggal = LocalDate.parse("2026-12-14"))
        val s = statusOperasional(ditutup, pada("2026-12-14", "10:00"))
        assertEquals(StatusBuka.TUTUP, s.status)
        assertEquals("Buka Selasa pukul 09.00", s.keterangan)
        // Sebelum jam buka pun tidak menjanjikan "Buka pukul 09.00" hari ini.
        assertEquals("Buka Selasa pukul 09.00", statusOperasional(ditutup, pada("2026-12-14", "07:00")).keterangan)
        // Esok harinya otomatis tidak berlaku.
        assertEquals(StatusBuka.BUKA, statusOperasional(ditutup, pada("2026-12-15", "10:00")).status)
        // Saklar mati atau tanggal kosong: tidak berpengaruh.
        assertEquals(StatusBuka.BUKA, statusOperasional(ditutup.copy(tutupHariIni = false), pada("2026-12-14", "10:00")).status)
        assertEquals(StatusBuka.BUKA, statusOperasional(ditutup.copy(tutupTanggal = null), pada("2026-12-14", "10:00")).status)
    }

    @Test
    fun tanpaJadwalSelaluTutup() {
        val bank = BankSampah(id = "x", nama = "Uji", alamat = "-", lat = 0.0, lng = 0.0)
        val s = statusOperasional(bank, pada("2026-12-14", "10:00"))
        assertEquals(StatusBuka.TUTUP, s.status)
        assertNull(s.keterangan)
    }

    @Test
    fun memakaiZonaWaktuYangDiberikan() {
        // Instan yang sama: 09.30 WIB (buka) = 02.30 UTC (belum buka).
        val instan = Instant.parse("2026-12-14T02:30:00Z")
        assertEquals(StatusBuka.BUKA, statusOperasional(gemahRipah, instan.atZone(wib)).status)
        assertEquals(StatusBuka.TUTUP, statusOperasional(gemahRipah, instan.atZone(ZoneOffset.UTC)).status)
    }

    @Test
    fun jadwalMingguanSeninSampaiMinggu() {
        val jadwal = gemahRipah.jadwalMingguan()
        assertEquals(HariOperasional.entries, jadwal.map { it.first })
        assertEquals("09.00–16.00", jadwal.first().second?.teks())
        assertNull(jadwal.last().second) // Minggu tutup
    }
}
