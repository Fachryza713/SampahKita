package com.sampahkita.app.ui.ubahpassword

import com.sampahkita.app.data.auth.PESAN_PASSWORD_LAMA_SALAH
import com.sampahkita.app.data.fake.FakeAuthRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UbahPasswordTest {

    private val valid = UbahPasswordUiState(passwordLama = "lama1234", passwordBaru = "baru12345", konfirmasi = "baru12345")

    @Test
    fun formValidBisaDisimpan() {
        assertTrue(valid.bisaSimpan)
        assertFalse(valid.copy(isLoading = true).bisaSimpan) // cegah tekan dua kali
        assertFalse(valid.copy(tersimpan = true).bisaSimpan)
    }

    @Test
    fun passwordBaruMengikutiAturanDaftar() {
        assertNotNull(valid.copy(passwordBaru = "abc123", konfirmasi = "abc123").validasi(FieldPassword.BARU))
        assertNotNull(valid.copy(passwordBaru = "abcdefgh", konfirmasi = "abcdefgh").validasi(FieldPassword.BARU))
        assertNotNull(valid.copy(konfirmasi = "baru1234x").validasi(FieldPassword.KONFIRMASI))
        assertNotNull(valid.copy(passwordLama = "").validasi(FieldPassword.LAMA))
    }

    @Test
    fun passwordBaruTidakBolehSamaDenganLama() {
        val sama = valid.copy(passwordBaru = "lama1234", konfirmasi = "lama1234")
        assertEquals("Tidak boleh sama dengan password lama", sama.validasi(FieldPassword.BARU))
        assertFalse(sama.bisaSimpan)
    }

    @Test
    fun errorPasswordLamaSalahTampilTanpaDisentuh() {
        val s = valid.copy(errorLama = PESAN_PASSWORD_LAMA_SALAH)
        assertEquals(PESAN_PASSWORD_LAMA_SALAH, s.errorUntuk(FieldPassword.LAMA))
        assertNull(s.errorUntuk(FieldPassword.BARU))
        assertFalse(s.bisaSimpan)
    }

    @Test
    fun fakeRepoMenggantiPassword() = runBlocking {
        val repo = FakeAuthRepository(FakeUserRepository(), jedaMs = 0)
        repo.login("nasabah", "123456").getOrThrow()

        assertEquals(PESAN_PASSWORD_LAMA_SALAH, repo.ubahPassword("salah123", "baru12345").exceptionOrNull()?.message)
        assertTrue(repo.ubahPassword("123456", "baru12345").isSuccess)

        repo.logout()
        assertTrue(repo.login("nasabah", "123456").isFailure)
        assertTrue(repo.login("nasabah", "baru12345").isSuccess)
    }
}
