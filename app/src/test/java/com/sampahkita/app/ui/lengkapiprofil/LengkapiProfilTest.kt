package com.sampahkita.app.ui.lengkapiprofil

import com.sampahkita.app.data.auth.DataLengkapiProfil
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.fake.FakeAuthRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.ui.register.FieldDaftar
import com.sampahkita.app.ui.register.StatusUsername
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LengkapiProfilTest {

    private fun repo() = FakeAuthRepository(FakeUserRepository(), jedaMs = 0)

    private val valid = LengkapiProfilUiState(
        email = FakeAuthRepository.EMAIL_GOOGLE,
        nama = "Pengguna Google",
        username = "pengguna.g",
        noHp = "0812-3456 7890",
        setuju = true,
        statusUsername = StatusUsername.Tersedia,
    )

    @Test
    fun formValidTanpaPassword() {
        assertTrue(valid.bisaSimpan)
        assertFalse(valid.copy(setuju = false).bisaSimpan)
        assertFalse(valid.copy(statusUsername = StatusUsername.Dipakai).bisaSimpan)
        assertFalse(valid.copy(isLoading = true).bisaSimpan) // cegah tekan dua kali
        assertFalse(valid.copy(sedangKeluar = true).bisaSimpan)
    }

    @Test
    fun validasiSamaSepertiDaftar() {
        assertNotNull(valid.copy(nama = "Ab").validasi(FieldDaftar.NAMA))
        assertNotNull(valid.copy(username = "a b").validasi(FieldDaftar.USERNAME))
        assertNotNull(valid.copy(noHp = "12345").validasi(FieldDaftar.NO_HP))
        // Error baru tampil setelah field disentuh.
        assertNull(valid.copy(nama = "Ab").errorUntuk(FieldDaftar.NAMA))
        assertNotNull(valid.copy(nama = "Ab", disentuh = setOf(FieldDaftar.NAMA)).errorUntuk(FieldDaftar.NAMA))
    }

    @Test
    fun akunGoogleBaruMelengkapiProfilSekali() = runBlocking {
        val repo = repo()
        val hasil = repo.masukGoogleSimulasi().getOrThrow()
        assertTrue(hasil is HasilGoogle.PerluLengkapiProfil)
        assertTrue(repo.statusSesi.first() is StatusSesi.PerluLengkapiProfil)
        assertNull(repo.currentUser.first()) // belum masuk penuh

        val dipakai = repo.lengkapiProfil(DataLengkapiProfil("Pengguna Google", "nasabah", "081234567890"))
        assertEquals(PESAN_USERNAME_DIPAKAI, dipakai.exceptionOrNull()?.message)

        val user = repo.lengkapiProfil(DataLengkapiProfil("Pengguna Google", "pengguna.g", "081234567890")).getOrThrow()
        assertEquals(Role.NASABAH, user.role)
        assertEquals(0L, user.saldo)
        assertEquals(FakeAuthRepository.EMAIL_GOOGLE, user.email)
        assertEquals(StatusSesi.Masuk(user), repo.statusSesi.first())
        assertFalse(repo.akunPunyaPassword())

        // Login Google berikutnya langsung masuk, tanpa profil ganda.
        repo.logout()
        assertEquals(StatusSesi.BelumMasuk, repo.statusSesi.first())
        assertEquals(HasilGoogle.SudahPunyaProfil(user), repo.masukGoogleSimulasi().getOrThrow())
        assertEquals(false, repo.cekUsernameTersedia("pengguna.g").getOrThrow())
        // Akun Google tidak bisa masuk dengan password kosong.
        repo.logout()
        assertTrue(repo.login(FakeAuthRepository.EMAIL_GOOGLE, "").isFailure)
    }

    @Test
    fun batalDiLengkapiProfilKembaliBelumMasuk() = runBlocking {
        val repo = repo()
        repo.masukGoogleSimulasi().getOrThrow()
        repo.logout()
        assertEquals(StatusSesi.BelumMasuk, repo.statusSesi.first())
        // Masuk Google lagi → diarahkan ke Lengkapi Profil lagi.
        assertTrue(repo.masukGoogleSimulasi().getOrThrow() is HasilGoogle.PerluLengkapiProfil)
    }

    @Test
    fun akunEmailTetapPunyaPassword() = runBlocking {
        val repo = repo()
        repo.register(DataPendaftaran("Andi Saputra", "andis", "andi@contoh.id", "081234567890", "abcd1234")).getOrThrow()
        assertTrue(repo.akunPunyaPassword())
        assertTrue(repo.statusSesi.first() is StatusSesi.Masuk)
    }
}
