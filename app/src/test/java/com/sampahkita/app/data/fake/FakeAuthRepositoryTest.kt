package com.sampahkita.app.data.fake

import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.Role
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAuthRepositoryTest {

    private fun repo() = FakeAuthRepository(FakeUserRepository(), jedaMs = 0)

    private val data = DataPendaftaran(
        nama = "Andi Saputra", username = "andis", email = "andi@contoh.id",
        noHp = "081234567890", password = "abcd1234",
    )

    @Test
    fun daftarMembuatNasabahYangLangsungLogin() = runBlocking {
        val repo = repo()
        val user = repo.register(data).getOrThrow()
        assertEquals(Role.NASABAH, user.role)
        assertEquals(0L, user.saldo)
        assertEquals(user, repo.currentUser.first())

        repo.logout()
        assertEquals("andis", repo.login("ANDIS", "abcd1234").getOrThrow().username)
    }

    @Test
    fun usernameDanEmailTidakBolehDobel() = runBlocking {
        val repo = repo()
        assertEquals(false, repo.cekUsernameTersedia("nasabah").getOrThrow())
        assertEquals(true, repo.cekUsernameTersedia("andis").getOrThrow())

        val usernameDobel = repo.register(data.copy(username = "nasabah"))
        assertEquals(PESAN_USERNAME_DIPAKAI, usernameDobel.exceptionOrNull()?.message)

        val emailDobel = repo.register(data.copy(email = "nasabah@sampahkita.id"))
        assertTrue(emailDobel.isFailure)
        assertEquals("Email sudah terdaftar, silakan masuk", emailDobel.exceptionOrNull()?.message)
    }
}
