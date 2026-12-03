package com.sampahkita.app.data.remote

import com.sampahkita.app.data.remote.PemilahNotifikasiBaru.Dokumen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PemilahNotifikasiBaruTest {

    private val t0 = Instant.parse("2026-12-03T07:00:00Z")
    private fun dok(id: String, menit: Long?, lokal: Boolean = false) =
        Dokumen(id, menit?.let { t0.plusSeconds(it * 60) }, lokal)

    @Test
    fun keadaanAwalDariCacheDanServerTidakDianggapBaru() {
        val p = PemilahNotifikasiBaru()
        // Cache: hanya "a". Server: "b" masuk saat aplikasi ditutup → tetap lama.
        assertTrue(p.pilah(listOf(dok("a", 0)), dariCache = true).isEmpty())
        assertTrue(p.pilah(listOf(dok("b", 5), dok("a", 0)), dariCache = false).isEmpty())
        // Setelah itu dokumen baru dari HP lain → baru.
        assertEquals(listOf("c"), p.pilah(listOf(dok("c", 10), dok("b", 5), dok("a", 0)), dariCache = false))
        // Snapshot berikutnya (mis. "c" ditandai dibaca) tidak memunculkan "c" lagi.
        assertTrue(p.pilah(listOf(dok("c", 10), dok("b", 5), dok("a", 0)), dariCache = false).isEmpty())
    }

    @Test
    fun tulisanHpSendiriTidakDimunculkan() {
        val p = PemilahNotifikasiBaru()
        p.pilah(listOf(dok("a", 0)), dariCache = false)
        // Notifikasi "Password diubah" ditulis HP ini: createdAt masih null & pending.
        assertTrue(p.pilah(listOf(dok("pw", null, lokal = true), dok("a", 0)), dariCache = false).isEmpty())
        // Dikonfirmasi server: sudah dikenal, tetap tidak dimunculkan.
        assertTrue(p.pilah(listOf(dok("pw", 3), dok("a", 0)), dariCache = false).isEmpty())
    }

    @Test
    fun dokumenLamaYangMasukJendelaKarenaPenghapusanTidakDianggapBaru() {
        val p = PemilahNotifikasiBaru()
        p.pilah(listOf(dok("c", 20), dok("b", 10)), dariCache = false)
        // "c" dihapus → "a" (lebih tua) masuk jendela limit.
        assertTrue(p.pilah(listOf(dok("b", 10), dok("a", 0)), dariCache = false).isEmpty())
    }

    @Test
    fun keadaanAwalKosongSemuaDokumenBerikutnyaBaru() {
        val p = PemilahNotifikasiBaru()
        assertTrue(p.pilah(emptyList(), dariCache = false).isEmpty())
        assertEquals(listOf("x", "y"), p.pilah(listOf(dok("x", 1), dok("y", 0)), dariCache = false))
    }
}
