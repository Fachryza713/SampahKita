package com.sampahkita.app.ui.common

import com.sampahkita.app.data.model.SatuanSampah
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun jumlahMemakaiSatuanItem() {
        assertEquals("1,5 kg", formatJumlah(1.5, SatuanSampah.KG))
        assertEquals("2,0 L", formatJumlah(2.0, SatuanSampah.LITER))
        assertEquals("100,0 L", formatJumlah(100.0, SatuanSampah.LITER))
    }

    @Test
    fun hargaPerSatuan() {
        assertEquals("Rp5.000/L", formatHargaSatuan(5_000, SatuanSampah.LITER))
        assertEquals("Rp12.000/kg", formatHargaSatuan(12_000, SatuanSampah.KG))
    }

    @Test
    fun totalKgDanLiterDipisah() {
        assertEquals("11,5 kg + 2,0 L", formatTotal(11.5, 2.0))
    }

    @Test
    fun totalYangNolDisembunyikan() {
        assertEquals("11,5 kg", formatTotal(11.5, 0.0))
        assertEquals("2,0 L", formatTotal(0.0, 2.0))
        assertEquals("0,0 kg", formatTotal(0.0, 0.0))
    }

    @Test
    fun persenDibulatkan() {
        assertEquals("38%", formatPersen(3.8, 10.0))
        assertEquals("100%", formatPersen(2.0, 2.0))
        assertEquals("<1%", formatPersen(0.5, 1_000.0))
        assertEquals("0%", formatPersen(0.0, 0.0))
    }

    @Test
    fun angkaUntukKolomInputTanpaSatuan() {
        assertEquals("1,5", formatAngkaJumlah(1.5))
        assertEquals("2", formatAngkaJumlah(2.0))
    }

    @Test
    fun jarakTetapDalamKilometer() {
        assertEquals("2,4 km", formatJarak(2.4))
        assertEquals("12,0 km", formatJarak(12.0))
    }
}
