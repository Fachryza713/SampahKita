package com.sampahkita.app.data.foto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AturanFotoTest {

    private fun pesanTolak(mime: String?, ukuran: Long? = 1_000, sdk: Int = 34): String? =
        try {
            periksaFotoAsli(mime, ukuran, sdk)
            null
        } catch (e: FotoTidakValidException) {
            e.message
        }

    @Test
    fun pngJpgHeicDiterima() {
        assertEquals(FormatFoto.PNG, periksaFotoAsli("image/png", 1_000, 34))
        assertEquals(FormatFoto.JPEG, periksaFotoAsli("image/jpeg", 1_000, 34))
        assertEquals(FormatFoto.JPEG, periksaFotoAsli("IMAGE/JPG", 1_000, 34))
        assertEquals(FormatFoto.HEIF, periksaFotoAsli("image/heic", 1_000, 28))
        assertEquals(FormatFoto.HEIF, periksaFotoAsli("image/heif", 1_000, 34))
        // Ukuran tidak diketahui tetap diproses.
        assertEquals(FormatFoto.JPEG, periksaFotoAsli("image/jpeg", null, 26))
    }

    @Test
    fun formatLainDitolak() {
        listOf("image/gif", "image/webp", "image/bmp", "video/mp4", "", null).forEach {
            assertEquals(it, PESAN_FORMAT_TIDAK_DIDUKUNG, pesanTolak(it))
        }
    }

    @Test
    fun lebihDari15MbDitolak() {
        assertNull(pesanTolak("image/jpeg", MAKS_UKURAN_ASLI_BYTE))
        assertEquals(PESAN_FOTO_TERLALU_BESAR, pesanTolak("image/jpeg", MAKS_UKURAN_ASLI_BYTE + 1))
    }

    @Test
    fun heicDiAndroid8Ditolak() {
        assertEquals(PESAN_HEIC_BUTUH_ANDROID_9, pesanTolak("image/heic", sdk = 27))
        assertEquals(PESAN_HEIC_BUTUH_ANDROID_9, pesanTolak("image/heif", sdk = 26))
        // PNG/JPG tetap bisa di Android 8.x (BitmapFactory).
        assertNull(pesanTolak("image/png", sdk = 26))
    }

    @Test
    fun sampleSizeMenjagaSisiPendekMinimal512() {
        assertEquals(1, hitungSampleSize(800, 600))
        assertEquals(2, hitungSampleSize(1100, 1024))
        // Foto 12 MP (4000x3000): 3000/4 = 750 ≥ 512, 3000/8 = 375 < 512.
        assertEquals(4, hitungSampleSize(4000, 3000))
        assertEquals(4, hitungSampleSize(3000, 4000))
        assertEquals(1, hitungSampleSize(300, 300))
    }

    @Test
    fun kompresPakaiKualitas80JikaSudahKecil() {
        val dicoba = mutableListOf<Pair<Int, Int>>()
        val hasil = kompresBertahap { sisi, q ->
            dicoba += sisi to q
            ByteArray(150 * 1024)
        }
        assertEquals(listOf(512 to 80), dicoba)
        assertEquals(150 * 1024, hasil.size)
    }

    @Test
    fun kualitasTurunSampai50LaluResize384() {
        val dicoba = mutableListOf<Pair<Int, Int>>()
        val hasil = kompresBertahap { sisi, q ->
            dicoba += sisi to q
            // 512 px selalu kebesaran; 384 px muat di kualitas 70.
            ByteArray(if (sisi == 512 || q > 70) 250 * 1024 else 180 * 1024)
        }
        assertEquals(
            listOf(512 to 80, 512 to 70, 512 to 60, 512 to 50, 384 to 80, 384 to 70),
            dicoba,
        )
        assertTrue(hasil.size <= MAKS_UKURAN_HASIL_BYTE)
    }

    @Test
    fun hasilAkhirTidakPernahLebihDari200Kb() {
        try {
            kompresBertahap { _, _ -> ByteArray(MAKS_UKURAN_HASIL_BYTE + 1) }
            fail("Harus ditolak")
        } catch (e: FotoTidakValidException) {
            assertEquals(PESAN_FOTO_RUSAK, e.message)
        }
        assertEquals(MAKS_UKURAN_HASIL_BYTE, kompresBertahap { _, _ -> ByteArray(MAKS_UKURAN_HASIL_BYTE) }.size)
    }
}
