package com.sampahkita.app.ui.register

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidasiDaftarTest {

    @Test
    fun nama() {
        assertNotNull(validasiNama("  "))
        assertNotNull(validasiNama("Al"))
        assertNull(validasiNama("Ani"))
        assertNotNull(validasiNama("a".repeat(51)))
    }

    @Test
    fun usernameDinormalisasiDanDivalidasi() {
        assertEquals("rina.l_01", normalisasiUsername("Rina.L_01 "))
        assertEquals("ujidaftar01".length, keHurufKecil("UjiDaftar01").length)
        assertNotNull(validasiUsername(normalisasiUsername("rin al")))  // spasi di tengah ditolak
        assertNull(validasiUsername("rina.l_01"))
        assertNotNull(validasiUsername("abc"))            // < 4
        assertNotNull(validasiUsername("a".repeat(21)))   // > 20
        assertNotNull(validasiUsername("rina-l"))         // tanda hubung
        assertNotNull(validasiUsername("rina@l"))
    }

    @Test
    fun email() {
        assertNull(validasiEmail("rina@contoh.id"))
        assertNotNull(validasiEmail("rina@contoh"))
        assertNotNull(validasiEmail("rina.contoh.id"))
        assertNotNull(validasiEmail(""))
    }

    @Test
    fun noHpFormatIndonesia() {
        assertNull(validasiNoHp("081234567890"))
        assertNull(validasiNoHp("0812-3456 7890"))   // spasi & tanda hubung diabaikan
        assertNull(validasiNoHp("+6281234567890"))
        assertNull(validasiNoHp("0812345678"))       // 10 digit
        assertNotNull(validasiNoHp("081234567"))      // 9 digit
        assertNotNull(validasiNoHp("081234567890123")) // 15 digit
        assertNotNull(validasiNoHp("6281234567890"))  // tanpa "+"
        assertNotNull(validasiNoHp("021234567890"))   // bukan 08
        assertEquals("081234567890", normalisasiNoHp("0812-3456 7890"))
    }

    @Test
    fun passwordDanKonfirmasi() {
        assertNotNull(validasiPassword("abc123"))     // < 8
        assertNotNull(validasiPassword("abcdefgh"))   // tanpa angka
        assertNotNull(validasiPassword("12345678"))   // tanpa huruf
        assertNull(validasiPassword("abcd1234"))
        assertNotNull(validasiKonfirmasi("abcd1234", "abcd1235"))
        assertNull(validasiKonfirmasi("abcd1234", "abcd1234"))
    }

    @Test
    fun kekuatanPassword() {
        assertEquals(KekuatanPassword.LEMAH, kekuatanPassword("abcdefgh"))
        assertEquals(KekuatanPassword.SEDANG, kekuatanPassword("abcd1234"))
        assertEquals(KekuatanPassword.SEDANG, kekuatanPassword("abcdefgh1234")) // panjang tapi seragam
        assertEquals(KekuatanPassword.KUAT, kekuatanPassword("Abcdefgh1234"))
        assertEquals(KekuatanPassword.KUAT, kekuatanPassword("abcdefgh123!"))
    }

    @Test
    fun formBaruTidakMenampilkanErrorSebelumDisentuh() {
        val awal = RegisterUiState()
        FieldDaftar.entries.forEach { assertNull(awal.errorUntuk(it)) }
        val disentuh = awal.copy(disentuh = setOf(FieldDaftar.NAMA))
        assertNotNull(disentuh.errorUntuk(FieldDaftar.NAMA))
        assertNull(disentuh.errorUntuk(FieldDaftar.EMAIL))
    }

    @Test
    fun formValidButuhUsernameTersediaDanPersetujuan() {
        val lengkap = RegisterUiState(
            nama = "Rina Lestari", username = "rinal", email = "rina@contoh.id", noHp = "081234567890",
            password = "abcd1234", konfirmasi = "abcd1234", setuju = true,
            statusUsername = StatusUsername.Tersedia,
        )
        assertEquals(true, lengkap.bisaDaftar)
        assertEquals(false, lengkap.copy(setuju = false).bisaDaftar)
        assertEquals(false, lengkap.copy(statusUsername = StatusUsername.Dipakai).bisaDaftar)
        assertEquals(false, lengkap.copy(statusUsername = StatusUsername.Mengecek).bisaDaftar)
        assertEquals(false, lengkap.copy(isLoading = true).bisaDaftar)
    }
}
