package com.sampahkita.app.ui.notifikasi

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeNotifikasiRepository
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.TipeNotifikasi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NotifikasiTest {

    private val sekarang = LocalDateTime.of(2026, 12, 3, 14, 0)
    private val hariIni = sekarang.toLocalDate()

    private fun notif(id: String, dibuat: String, tipe: TipeNotifikasi = TipeNotifikasi.INFO, refId: String? = null) =
        Notifikasi(id, "Judul $id", "Isi $id", tipe, refId, dibaca = false, dibuat = dibuat)

    @Test
    fun kelompokHariIniKemarinLebihLama() {
        assertEquals(KelompokWaktu.HARI_INI, kelompokWaktu("2026-12-03 00:01", hariIni))
        assertEquals(KelompokWaktu.KEMARIN, kelompokWaktu("2026-12-02 23:59", hariIni))
        assertEquals(KelompokWaktu.LEBIH_LAMA, kelompokWaktu("2026-12-01 10:00", hariIni))
        // Jam HP meleset sehingga tanggal di masa depan: tetap "Hari ini".
        assertEquals(KelompokWaktu.HARI_INI, kelompokWaktu("2026-12-04 08:00", hariIni))
        // Pergantian tahun.
        assertEquals(KelompokWaktu.KEMARIN, kelompokWaktu("2026-12-31 22:00", LocalDate.of(2027, 1, 1)))
        assertEquals(KelompokWaktu.LEBIH_LAMA, kelompokWaktu("bukan tanggal", hariIni))
    }

    @Test
    fun kelompokkanUrutTerbaruDanLewatiKelompokKosong() {
        val hasil = kelompokkanNotifikasi(
            listOf(
                notif("a", "2026-11-20 08:00"),
                notif("b", "2026-12-03 09:00"),
                notif("c", "2026-12-03 13:30"),
                notif("d", "2026-11-28 10:00"),
            ),
            hariIni,
        )
        assertEquals(listOf(KelompokWaktu.HARI_INI, KelompokWaktu.LEBIH_LAMA), hasil.map { it.waktu })
        assertEquals(listOf("c", "b"), hasil[0].notifikasi.map { it.id })
        assertEquals(listOf("d", "a"), hasil[1].notifikasi.map { it.id })
        assertTrue(kelompokkanNotifikasi(emptyList(), hariIni).isEmpty())
    }

    @Test
    fun waktuRelatifMenitJamHariLaluTanggal() {
        assertEquals("Baru saja", waktuRelatif("2026-12-03 14:00", sekarang))
        assertEquals("Baru saja", waktuRelatif("2026-12-03 14:05", sekarang)) // jam HP di belakang
        assertEquals("1 menit lalu", waktuRelatif("2026-12-03 13:59", sekarang))
        assertEquals("5 menit lalu", waktuRelatif("2026-12-03 13:55", sekarang))
        assertEquals("59 menit lalu", waktuRelatif("2026-12-03 13:01", sekarang))
        assertEquals("1 jam lalu", waktuRelatif("2026-12-03 13:00", sekarang))
        assertEquals("23 jam lalu", waktuRelatif("2026-12-02 14:01", sekarang))
        assertEquals("1 hari lalu", waktuRelatif("2026-12-02 14:00", sekarang))
        assertEquals("6 hari lalu", waktuRelatif("2026-11-27 14:00", sekarang))
        assertEquals("26 Nov 2026", waktuRelatif("2026-11-26 14:00", sekarang))
        assertEquals("rusak", waktuRelatif("rusak", sekarang))
    }

    @Test
    fun teksBadgeHilangSaatNolDanSembilanPlus() {
        assertNull(teksBadge(0))
        assertNull(teksBadge(-1))
        assertEquals("1", teksBadge(1))
        assertEquals("9", teksBadge(9))
        assertEquals("9+", teksBadge(10))
        assertEquals("9+", teksBadge(42))
    }

    @Test
    fun tujuanMenurutTipeDanPeran() {
        val setor = notif("s", "2026-12-03 10:00", TipeNotifikasi.SETOR, refId = "SK-20261203-AB12")
        val cair = notif("p", "2026-12-03 10:00", TipeNotifikasi.PENCAIRAN, refId = "trx-9")
        assertEquals(TujuanNotifikasi.DetailTransaksi(tiketId = "SK-20261203-AB12"), tujuanNotifikasi(setor, Role.NASABAH))
        assertEquals(TujuanNotifikasi.DetailTransaksi(transaksiId = "trx-9"), tujuanNotifikasi(cair, Role.NASABAH))
        assertEquals(TujuanNotifikasi.Tiket, tujuanNotifikasi(notif("t", "", TipeNotifikasi.TIKET), Role.NASABAH))
        assertNull(tujuanNotifikasi(notif("i", "", TipeNotifikasi.INFO), Role.NASABAH))
        assertEquals(TujuanNotifikasi.ValidasiPencairan, tujuanNotifikasi(cair, Role.PETUGAS))
        assertNull(tujuanNotifikasi(notif("i", "", TipeNotifikasi.INFO), Role.PETUGAS))
    }

    @Test
    fun repositoryPalsuTandaiHapusDanHitungBelumDibaca() = runBlocking {
        val repo = FakeNotifikasiRepository { sekarang }
        repeat(12) { repo.tambah("u-1", "J$it", "I$it", TipeNotifikasi.INFO) }
        assertEquals(10, repo.jumlahBelumDibaca("u-1").first()) // dibatasi untuk badge "9+"

        val semua = repo.notifikasi("u-1").first()
        assertEquals("J11", semua.first().judul) // terbaru dulu
        repo.tandaiDibaca("u-1", semua.first().id)
        repo.hapus("u-1", semua.last().id)
        assertEquals(10, repo.jumlahBelumDibaca("u-1").first())
        assertEquals(11, repo.notifikasi("u-1").first().size)

        repo.tandaiSemuaDibaca("u-1")
        assertEquals(0, repo.jumlahBelumDibaca("u-1").first())
        assertEquals(0, repo.jumlahBelumDibaca("u-lain").first())
    }

    @Test
    fun notifikasiBaruHanyaYangMasukSetelahListenerAktif() = runBlocking {
        val repo = FakeNotifikasiRepository { sekarang }
        repo.tambah("u-1", "Lama", "", TipeNotifikasi.INFO)
        val diterima = async { repo.notifikasiBaru("u-1").take(1).toList() }
        yield() // listener aktif, keadaan awal tercatat
        repo.tambah("u-lain", "Bukan milik u-1", "", TipeNotifikasi.INFO)
        repo.tambah("u-1", "Baru", "", TipeNotifikasi.SETOR)
        assertEquals(listOf("Baru"), diterima.await().map { it.judul })
    }

    @Test
    fun pengajuanPencairanMemberiTahuPetugasUnitItu() = runBlocking {
        val notifikasi = FakeNotifikasiRepository { sekarang }
        val users = FakeUserRepository()
        val repo = FakeTransaksiRepository(users, sekarang = { sekarang }, notifikasi = notifikasi)
        val bs01 = DummyData.bankSampah.first { it.id == "bs-01" }

        repo.ajukan(DummyData.nasabah, 10_000, bs01)
        val masuk = notifikasi.notifikasi(DummyData.petugas.id).first()
        assertEquals(1, masuk.size)
        assertEquals(TipeNotifikasi.PENCAIRAN, masuk[0].tipe)
        assertEquals("Pengajuan pencairan baru", masuk[0].judul)
        assertTrue(masuk[0].isi.contains("Rp10.000"))

        // Unit lain tidak punya petugas demo → tidak ada notifikasi baru.
        repo.ajukan(DummyData.nasabah, 5_000, DummyData.bankSampah.first { it.id == "bs-02" })
        assertEquals(1, notifikasi.notifikasi(DummyData.petugas.id).first().size)

        // Ditolak → nasabah diberi tahu beserta alasannya.
        repo.tolak(masuk[0].refId!!, DummyData.petugas, "Saldo dipakai untuk setoran")
        val nasabah = notifikasi.notifikasi(DummyData.nasabah.id).first()
        assertEquals("Pencairan ditolak", nasabah[0].judul)
        assertTrue(nasabah[0].isi.endsWith("Saldo dipakai untuk setoran"))
    }
}
