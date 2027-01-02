package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.POLA_KODE_TIKET
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FakeTiketRepositoryTest {

    private var waktu = LocalDateTime.of(2026, 11, 20, 23, 10)
    private val users = FakeUserRepository()
    private val transaksi = FakeTransaksiRepository(users, sekarang = { waktu })
    private val repo = FakeTiketRepository(users, transaksi, FakeKategoriRepository(), sekarang = { waktu })
    private val nasabah = DummyData.nasabah
    private val items = listOf(ItemSetor("k-01", 1.5))

    @Test
    fun kodeTiketBerformatSkTanggalDanAcak() = runBlocking {
        val kode = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori).kodeQr
        assertTrue(kode, POLA_KODE_TIKET.matches(kode))
        assertTrue(kode.startsWith("SK-20261120-"))
    }

    @Test
    fun tiketBaruMenjadiAktifDanBerlaku24Jam() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-02", items, DummyData.kategori)
        val aktif = repo.tiketAktif(nasabah.id).first()
        assertEquals(tiket.id, aktif?.id)
        assertEquals(StatusTiket.MENUNGGU, aktif?.status)
        assertEquals("2026-11-21 23:10", aktif?.berlakuSampai)
        // Tiket nasabah lain tidak ikut.
        assertNull(repo.tiketAktif("u-lain").first())
    }

    @Test
    fun tiketDibatalkanTidakLagiAktif() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        repo.batalkan(tiket.id)
        assertNull(repo.tiketAktif(nasabah.id).first())
    }

    @Test
    fun tiketLewat24JamJadiKedaluwarsa() = runBlocking {
        repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        waktu = waktu.plusHours(25)
        assertNull(repo.tiketAktif(nasabah.id).first())
        assertEquals(StatusTiket.KEDALUWARSA, repo.tiketSaya(nasabah.id).first().first().status)
    }

    @Test
    fun konfirmasiSetoranMenambahSaldoDanMencatatTransaksi() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", listOf(ItemSetor("k-01", 1.0), ItemSetor("k-02", 1.0)), DummyData.kategori)
        val saldoAwal = users.getUser(nasabah.id)!!.saldo
        val kgAwal = users.getUser(nasabah.id)!!.totalKg

        // Kardus 2,0 kg × Rp2.500 + Botol PET 1,5 kg × Rp4.000 (harga bs-01 = harga dasar).
        val hasil = repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 2.0, "k-02" to 1.5), DummyData.petugas)

        assertEquals(11_000L, hasil.total)
        assertEquals(3.5, hasil.totalKg, 0.0)
        assertEquals(saldoAwal + 11_000, users.getUser(nasabah.id)!!.saldo)
        assertEquals(kgAwal + 3.5, users.getUser(nasabah.id)!!.totalKg, 0.001)
        val setor = transaksi.riwayat(nasabah.id).first().first()
        assertEquals(JenisTransaksi.SETOR, setor.jenis)
        assertEquals(11_000L, setor.nominal)
        assertEquals("Setor Kardus 2,0 kg & Botol PET 1,5 kg", setor.keterangan)
        assertEquals(StatusTiket.SELESAI, repo.cariByKode(tiket.kodeQr)?.status)
    }

    @Test
    fun setoranCampuranMengisiTotalKgDanTotalLiter() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", listOf(ItemSetor("k-01", 1.0), ItemSetor("k-06", 1.0)), DummyData.kategori)
        val awal = users.getUser(nasabah.id)!!

        // Kardus 2,0 kg × Rp2.500 + Minyak Jelantah 1,5 L × Rp5.000.
        val hasil = repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 2.0, "k-06" to 1.5), DummyData.petugas)

        assertEquals(12_500L, hasil.total)
        assertEquals(2.0, hasil.totalKg, 0.0)
        assertEquals(1.5, hasil.totalLiter, 0.0)
        val akhir = users.getUser(nasabah.id)!!
        assertEquals(awal.saldo + 12_500, akhir.saldo)
        assertEquals(awal.totalKg + 2.0, akhir.totalKg, 0.001)
        assertEquals(awal.totalLiter + 1.5, akhir.totalLiter, 0.001)
        val setor = transaksi.riwayat(nasabah.id).first().first()
        assertEquals("Setor Kardus 2,0 kg & Minyak Jelantah 1,5 L", setor.keterangan)
        assertEquals(listOf(5_000L, 7_500L), setor.rincian.map { it.subtotal })
    }

    @Test
    fun tiketYangSamaTidakBisaDikonfirmasiDuaKali() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 1.5), DummyData.petugas)
        val saldo = users.getUser(nasabah.id)!!.saldo
        try {
            repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 1.5), DummyData.petugas)
            fail("Konfirmasi kedua harus gagal")
        } catch (e: OperasiGagalException) {
            assertEquals("Tiket sudah dipakai", e.message)
        }
        assertEquals(saldo, users.getUser(nasabah.id)!!.saldo)
    }

    @Test
    fun tiketKedaluwarsaTidakBisaDikonfirmasi() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        waktu = waktu.plusHours(25)
        try {
            repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 1.5), DummyData.petugas)
            fail("Tiket kedaluwarsa harus ditolak")
        } catch (e: OperasiGagalException) {
            assertEquals("Tiket kedaluwarsa", e.message)
        }
    }
    @Test
    fun tiketDipantauBerubahJadiSelesaiDenganTotal() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        assertEquals(StatusTiket.MENUNGGU, repo.tiket(nasabah.id, tiket.id).first()?.status)
        assertNull(repo.tiket(nasabah.id, tiket.id).first()?.total)

        val hasil = repo.konfirmasiSetoran(tiket.id, mapOf("k-01" to 2.0), DummyData.petugas)
        val selesai = repo.tiket(nasabah.id, tiket.id).first()!!
        assertEquals(StatusTiket.SELESAI, selesai.status)
        assertEquals(hasil.total, selesai.total)
        assertEquals(2.0, selesai.totalKgAktual, 0.0)
        assertNull(repo.tiket(nasabah.id, "tidak-ada").first())
        // Tiket nasabah lain tidak bisa dipantau.
        assertNull(repo.tiket("u-lain", tiket.id).first())
    }

    @Test
    fun cariByIdUntukQr() = runBlocking {
        val tiket = repo.buatTiket(nasabah, "bs-01", items, DummyData.kategori)
        assertEquals(tiket.kodeQr, repo.cariById(tiket.id)?.kodeQr)
        assertNull(repo.cariById("tidak-ada"))
        waktu = waktu.plusHours(25)
        assertEquals(StatusTiket.KEDALUWARSA, repo.cariById(tiket.id)?.status)
    }
}
