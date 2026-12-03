package com.sampahkita.app.ui.lupapassword

import com.sampahkita.app.data.fake.FakeAuthRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LupaPasswordTest {

    @Test
    fun emailAtauUsernameDiterima() {
        assertNotNull(LupaPasswordUiState(identifier = "  ").errorIdentifier)
        assertNotNull(LupaPasswordUiState(identifier = "budi@contoh").errorIdentifier)
        assertNull(LupaPasswordUiState(identifier = "budi@contoh.id").errorIdentifier)
        assertNull(LupaPasswordUiState(identifier = "budi.s").errorIdentifier) // username
    }

    @Test
    fun errorBaruTampilSetelahDisentuh() {
        assertNull(LupaPasswordUiState().errorTampil())
        assertNotNull(LupaPasswordUiState(disentuh = true).errorTampil())
    }

    @Test
    fun kirimUlangMenungguHitungMundur() {
        val siap = LupaPasswordUiState(identifier = "budi@contoh.id")
        assertTrue(siap.bisaKirim)
        assertFalse(siap.copy(isLoading = true).bisaKirim)
        assertFalse(siap.copy(terkirim = true, sisaDetik = JEDA_KIRIM_ULANG_DETIK).bisaKirim)
        assertTrue(siap.copy(terkirim = true, sisaDetik = 0).bisaKirim)
    }

    @Test
    fun akunTidakTerdaftarTetapBerhasil() = runBlocking {
        val repo = FakeAuthRepository(FakeUserRepository(), jedaMs = 0)
        assertTrue(repo.kirimLinkResetPassword("tidak.ada@contoh.id").isSuccess)
        assertTrue(repo.kirimLinkResetPassword("nasabah").isSuccess)
    }
}
