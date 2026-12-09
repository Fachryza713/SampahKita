package com.sampahkita.app.ui.editprofil

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeAuthRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.ui.register.StatusUsername
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditProfilTest {

    private val awal = DummyData.nasabah.copy(noHp = "081234567890")
    private val terisi = EditProfilUiState(awal = awal, nama = awal.nama, username = awal.username, noHp = awal.noHp)

    @Test
    fun tanpaPerubahanTidakBisaSimpan() {
        assertFalse(terisi.adaPerubahan)
        assertFalse(terisi.bisaSimpan)
        // Hanya spasi di ujung atau pemisah no. HP: bukan perubahan.
        assertFalse(terisi.copy(nama = " ${awal.nama} ", noHp = "0812-3456 7890").adaPerubahan)
    }

    @Test
    fun ubahNamaValidBisaSimpan() {
        val s = terisi.copy(nama = "Rina Lestari Baru")
        assertTrue(s.bisaSimpan)
        assertFalse(s.copy(nama = "Ri").bisaSimpan) // validasi sama seperti Daftar
        assertFalse(s.copy(isLoading = true).bisaSimpan)
    }

    @Test
    fun usernameBaruHarusTersedia() {
        val s = terisi.copy(username = "rina.baru")
        assertTrue(s.usernameBerubah)
        assertFalse(s.bisaSimpan)
        assertFalse(s.copy(statusUsername = StatusUsername.Dipakai).bisaSimpan)
        assertTrue(s.copy(statusUsername = StatusUsername.Tersedia).bisaSimpan)
        // Kembali ke username lama (huruf besar diabaikan) tidak perlu dicek lagi.
        val kembali = terisi.copy(username = awal.username.uppercase(), nama = "Rina Lestari Baru")
        assertFalse(kembali.usernameBerubah)
        assertNull(kembali.validasi(FieldEdit.USERNAME))
        assertTrue(kembali.bisaSimpan)
    }

    @Test
    fun simpanUsernameBaruDanLoginDenganUsernameItu() = runBlocking {
        val users = FakeUserRepository()
        val auth = FakeAuthRepository(users, jedaMs = 0)
        val id = DummyData.nasabah.id

        users.ubahProfil(id, nama = "Nama Baru", noHp = "089876543210", usernameBaru = "Nasabah.Baru")

        val u = users.getUser(id)!!
        assertEquals("Nama Baru", u.nama)
        assertEquals("089876543210", u.noHp)
        assertEquals("nasabah.baru", u.username)
        assertFalse(auth.cekUsernameTersedia("nasabah.baru").getOrThrow())
        assertTrue(auth.cekUsernameTersedia(DummyData.nasabah.username).getOrThrow())
        assertEquals(id, auth.login("nasabah.baru", "123456").getOrThrow().id)
    }

    @Test
    fun tombolFotoMengikutiStatus() {
        val jpeg = ByteArray(10)
        // Belum punya foto: tidak ada "Hapus Foto".
        assertFalse(terisi.punyaFoto)
        assertFalse(terisi.bisaHapusFoto)
        assertTrue(terisi.bisaGantiFoto)

        val pratinjau = terisi.copy(pratinjauFoto = jpeg)
        assertTrue(pratinjau.bisaSimpanFoto)
        assertTrue(pratinjau.adaYangBelumDisimpan) // keluar tanpa simpan → dialog buang perubahan
        assertFalse(pratinjau.copy(online = false).bisaSimpanFoto)

        // Saat upload: semua tombol foto dan Simpan profil nonaktif.
        val unggah = pratinjau.copy(mengunggahFoto = true, nama = "Rina Lestari Baru")
        assertFalse(unggah.bisaSimpanFoto)
        assertFalse(unggah.bisaGantiFoto)
        assertFalse(unggah.bisaSimpan)

        val punya = terisi.copy(fotoVersi = 1L)
        assertTrue(punya.bisaHapusFoto)
        assertFalse(punya.copy(online = false).bisaHapusFoto)
        assertFalse(punya.copy(memprosesFoto = true).bisaHapusFoto)
    }

    @Test
    fun uploadGantiDanHapusFotoDiRepositoryPalsu() = runBlocking {
        val users = FakeUserRepository()
        val id = DummyData.nasabah.id
        assertNull(users.getUser(id)!!.fotoVersi)
        assertNull(users.fotoProfil(id).first())

        users.uploadFoto(id, byteArrayOf(1, 2, 3))
        val versi1 = users.getUser(id)!!.fotoVersi!!
        assertArrayEquals(byteArrayOf(1, 2, 3), users.fotoProfil(id).first())

        // Ganti foto: versi (kunci cache) selalu berubah.
        users.uploadFoto(id, byteArrayOf(4, 5))
        assertNotEquals(versi1, users.getUser(id)!!.fotoVersi)
        assertArrayEquals(byteArrayOf(4, 5), users.fotoProfil(id).first())
        // Akun lain tidak ikut berubah.
        assertNull(users.fotoProfil(DummyData.petugas.id).first())

        users.hapusFoto(id)
        assertNull(users.getUser(id)!!.fotoVersi)
        assertNull(users.fotoProfil(id).first())
    }

    @Test(expected = OperasiGagalException::class)
    fun usernameMilikAkunLainDitolak() = runBlocking {
        FakeUserRepository().ubahProfil(
            DummyData.nasabah.id,
            nama = "Nama",
            noHp = "081234567890",
            usernameBaru = DummyData.petugas.username,
        )
    }
}
