package com.sampahkita.app.ui.tiket

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DropOffPassTest {

    private val tiket = TiketSetor(
        id = "SK-20261209-A7K2", kodeQr = "SK-20261209-A7K2", bankSampahId = "bs-01",
        items = listOf(ItemSetor("k-01", 1.5, beratAktualKg = 1.75), ItemSetor("k-02", 1.0, beratAktualKg = 0.5)),
        status = StatusTiket.MENUNGGU, dibuat = "2026-12-09 10:00",
    )

    @Test
    fun hitungMundurMasaBerlaku() {
        assertEquals("24:00:00", teksSisaWaktu(tiket.berlakuSampai, LocalDateTime.of(2026, 12, 9, 10, 0)))
        assertEquals("00:00:01", teksSisaWaktu(tiket.berlakuSampai, LocalDateTime.of(2026, 12, 10, 9, 59, 59)))
        assertEquals("01:02:03", teksSisaWaktu(tiket.berlakuSampai, LocalDateTime.of(2026, 12, 10, 8, 57, 57)))
        assertNull(teksSisaWaktu(tiket.berlakuSampai, LocalDateTime.of(2026, 12, 10, 10, 0)))
        assertNull(teksSisaWaktu("bukan tanggal", LocalDateTime.of(2026, 12, 10, 10, 0)))
    }

    @Test
    fun menungguLewatMasaBerlakuJadiKedaluwarsa() {
        assertEquals(StatusTiket.MENUNGGU, tiket.statusPada(LocalDateTime.of(2026, 12, 10, 10, 0)))
        assertEquals(StatusTiket.KEDALUWARSA, tiket.statusPada(LocalDateTime.of(2026, 12, 10, 10, 0, 1)))
        // Status akhir tidak berubah karena waktu.
        val selesai = tiket.copy(status = StatusTiket.SELESAI)
        assertEquals(StatusTiket.SELESAI, selesai.statusPada(LocalDateTime.of(2027, 1, 1, 0, 0)))
    }

    @Test
    fun totalKgDariHasilTimbangan() {
        assertEquals(2.25, tiket.totalKgAktual, 1e-9)
        assertEquals(0.0, tiket.copy(items = listOf(ItemSetor("k-01", 1.5))).totalKgAktual, 0.0)
        assertEquals(0.0, tiket.totalLiterAktual, 0.0)
    }

    @Test
    fun totalAktualMemisahkanKgDanLiter() {
        val campuran = tiket.copy(items = tiket.items + ItemSetor("k-06", 1.0, beratAktualKg = 1.5))
        assertEquals(2.25, campuran.totalKgAktual, 1e-9)
        assertEquals(1.5, campuran.totalLiterAktual, 1e-9)
    }

    @Test
    fun ringkasanFormMemisahkanKgDanLiter() {
        val state = TiketSetorUiState(kategori = DummyData.kategori, dipilih = mapOf("k-06" to 2.0, "k-01" to 1.5, "k-02" to 1.0))
        assertEquals(2.5, state.totalKg, 1e-9)
        assertEquals(2.0, state.totalLiter, 1e-9)
        assertEquals(17_750L, state.estimasi) // 3.750 + 4.000 + 10.000
    }
}
