package com.sampahkita.app.data.remote

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.data.lokasi.jarakKm
import com.sampahkita.app.data.repository.POLA_KODE_TIKET
import com.sampahkita.app.data.repository.buatKodeTiket
import com.sampahkita.app.data.repository.urutkanBankSampah
import com.sampahkita.app.ui.common.formatJarak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class UrutanBankSampahTest {

    @Test
    fun tanpaLokasiUrutNamaDanJarakKosong() {
        val hasil = urutkanBankSampah(DummyData.bankSampah, posisi = null)
        assertEquals(hasil.map { it.nama }.sortedBy { it.lowercase() }, hasil.map { it.nama })
        assertTrue(hasil.all { it.jarakKm == null })
    }

    @Test
    fun denganLokasiUrutTerdekat() {
        // Tepat di Bank Sampah Surolaras (bs-04).
        val surolaras = DummyData.bankSampah.first { it.id == "bs-04" }
        val hasil = urutkanBankSampah(DummyData.bankSampah, Koordinat(surolaras.lat, surolaras.lng))
        assertEquals("bs-04", hasil.first().id)
        assertEquals(0.0, hasil.first().jarakKm!!, 0.001)
        assertEquals(hasil.map { it.jarakKm }.sortedBy { it }, hasil.map { it.jarakKm })
    }

    @Test
    fun dariUiiJaraknyaPuluhanKmBukanRibuan() {
        // Lokasi Genymotion untuk uji: sekitar UII/Jogja.
        val hasil = urutkanBankSampah(DummyData.bankSampah, Koordinat(-7.7713, 110.3775))
        assertEquals(listOf("bs-02", "bs-04", "bs-01", "bs-03"), hasil.map { it.id })
        assertTrue(hasil.all { it.jarakKm!! < 20.0 })
        assertEquals("1,4 km", formatJarak(hasil.first().jarakKm!!))
    }

    @Test
    fun jarakHaversineMasukAkal() {
        // Dua titik di Yogyakarta ±7 km garis lurus.
        val pogung = Koordinat(-7.7569, 110.3772)
        assertEquals(7.0, jarakKm(pogung, -7.8176, 110.3612), 0.5)
        assertEquals("2,4 km", formatJarak(2.4))
    }

    @Test
    fun kodeTiketSesuaiPola() {
        repeat(50) { i ->
            val kode = buatKodeTiket(LocalDate.of(2026, 12, 3), Random(i))
            assertTrue(kode, POLA_KODE_TIKET.matches(kode))
            assertTrue(kode.startsWith("SK-20261203-"))
        }
    }
}
