package com.sampahkita.app.ui

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.ui.pencairan.PencairanUiState
import com.sampahkita.app.ui.petugas.scan.HasilScan
import com.sampahkita.app.ui.petugas.scan.ScanUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Aksi yang mengubah saldo dinonaktifkan saat offline. */
class OfflineTest {

    @Test
    fun pengajuanPencairanHanyaSaatOnline() {
        val siap = PencairanUiState(
            saldo = 45_500,
            bankList = DummyData.bankSampah,
            bankTerpilih = DummyData.bankSampah.first(),
            inputNominal = "10000",
        )
        assertTrue(siap.bisaAjukan)
        assertFalse(siap.copy(online = false).bisaAjukan)
        assertFalse(siap.copy(isMengirim = true).bisaAjukan) // mencegah klik ganda
    }

    @Test
    fun konfirmasiSetoranHanyaSaatOnline() {
        val tiket = TiketSetor(
            id = "t-1",
            kodeQr = "SK-20261203-AB12",
            bankSampahId = "bs-01",
            items = listOf(ItemSetor(kategoriId = "k-01", perkiraanKg = 1.0)),
            status = StatusTiket.MENUNGGU,
            dibuat = "2026-12-03 09:00",
            nasabahId = DummyData.nasabah.id,
        )
        val siap = ScanUiState(
            hasil = HasilScan.Ditemukan(tiket, "Nasabah", kategori = emptyList()),
            beratInput = mapOf("k-01" to "1,5"),
        )
        assertTrue(siap.bisaKonfirmasi)
        assertFalse(siap.copy(online = false).bisaKonfirmasi)
        assertFalse(siap.copy(isMenyimpan = true).bisaKonfirmasi) // mencegah klik ganda
    }
}
