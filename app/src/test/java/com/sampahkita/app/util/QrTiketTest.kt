package com.sampahkita.app.util

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class QrTiketTest {

    private val tiket = TiketSetor(
        id = "SK-20261209-A7K2", kodeQr = "SK-20261209-A7K2", bankSampahId = "bs-01",
        items = listOf(ItemSetor("k-01", 1.5)), status = StatusTiket.MENUNGGU,
        dibuat = "2026-12-09 10:00", nasabahId = "u-001", nasabahNama = "Budi Santoso",
    )

    @Test
    fun isiQrBerformatSampahKita() {
        assertEquals("sampahkita://tiket/SK-20261209-A7K2?k=SK-20261209-A7K2", buatIsiQr(tiket))
        assertEquals("sampahkita://tiket/aB3xYz9QwErTy12345Zx?k=SK-20261209-A7K2", buatIsiQr("aB3xYz9QwErTy12345Zx", "SK-20261209-A7K2"))
    }

    @Test
    fun isiQrTanpaDataPribadiAtauNominal() {
        val isi = buatIsiQr(tiket)
        assertFalse(isi.contains("Budi"))
        assertFalse(isi.contains("u-001"))
        assertFalse(isi.contains("bs-01"))
    }

    @Test
    fun bacaBolakBalik() {
        assertEquals(TiketQr("SK-20261209-A7K2", "SK-20261209-A7K2"), bacaIsiQr(buatIsiQr(tiket)))
        assertEquals(TiketQr("tk-1", "SK-20261209-A7K2"), bacaIsiQr(buatIsiQr("tk-1", "SK-20261209-A7K2")))
    }

    @Test
    fun bacaToleranSpasiDanHurufBesarKecil() {
        assertEquals(
            TiketQr("tk-1", "SK-20261209-A7K2"),
            bacaIsiQr("  SAMPAHKITA://TIKET/tk-1?k=sk-20261209-a7k2\n"),
        )
    }

    @Test
    fun bukanQrSampahKitaDitolak() {
        assertNull(bacaIsiQr(""))
        assertNull(bacaIsiQr("https://www.google.com"))
        assertNull(bacaIsiQr("SK-20261209-A7K2"))
        assertNull(bacaIsiQr("https://sampahkita/tiket/tk-1?k=SK-20261209-A7K2"))
        // Kode tidak berformat SK-yyyyMMdd-XXXX.
        assertNull(bacaIsiQr("sampahkita://tiket/tk-1?k=ABC"))
        assertNull(bacaIsiQr("sampahkita://tiket/tk-1"))
        // Id berisi "/" (path Firestore tidak valid) atau parameter tambahan.
        assertNull(bacaIsiQr("sampahkita://tiket/a/b?k=SK-20261209-A7K2"))
        assertNull(bacaIsiQr("sampahkita://tiket/tk-1?k=SK-20261209-A7K2&x=1"))
        assertNull(bacaIsiQr("sampahkita://tiket/?k=SK-20261209-A7K2"))
    }
}
