package com.sampahkita.app.ui.petugas

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeKategoriRepository
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.ui.petugas.katalog.validasiHarga
import com.sampahkita.app.ui.petugas.scan.parseBerat
import com.sampahkita.app.ui.petugas.scan.periksaTiket
import com.sampahkita.app.ui.petugas.scan.pesanJumlahTidakValid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PetugasTest {

    private val sekarang = LocalDateTime.of(2026, 11, 20, 23, 30)
    private val tiket = TiketSetor(
        id = "tk-12", kodeQr = "SK-20261120-0012", bankSampahId = "bs-01",
        items = listOf(ItemSetor("k-01", 1.5)), status = StatusTiket.MENUNGGU,
        dibuat = "2026-11-20 23:10", nasabahId = "u-001",
    )

    @Test
    fun periksaTiketValidDanSemuaKasusError() {
        assertNull(periksaTiket(tiket, tiket.kodeQr, "bs-01", null, sekarang))
        assertTrue(periksaTiket(null, "SK-X", "bs-01", null, sekarang)!!.contains("tidak ditemukan"))
        assertTrue(periksaTiket(tiket.copy(status = StatusTiket.SELESAI), "", "bs-01", null, sekarang)!!.contains("sudah dipakai"))
        assertTrue(periksaTiket(tiket.copy(status = StatusTiket.BATAL), "", "bs-01", null, sekarang)!!.contains("dibatalkan"))
        assertTrue(periksaTiket(tiket, "", "bs-01", null, sekarang.plusDays(2))!!.contains("kedaluwarsa"))
        assertTrue(periksaTiket(tiket, "", "bs-02", "Bank Sampah Lestari Pogung", sekarang)!!.contains("bukan unit Anda"))
    }

    @Test
    fun parseBeratTerimaKomaDanBatasi() {
        assertEquals(1.5, parseBerat("1,5")!!, 0.0)
        assertEquals(2.0, parseBerat("2.0")!!, 0.0)
        assertNull(parseBerat("0"))
        assertNull(parseBerat("100,5"))
        assertNull(parseBerat(""))
    }

    @Test
    fun validasiHargaKatalog() {
        assertNull(validasiHarga("2500"))
        assertNotNull(validasiHarga("0"))
        assertNotNull(validasiHarga(""))
        assertNotNull(validasiHarga("1000001"))
        assertEquals("Harga maksimal Rp1.000.000/kg", validasiHarga("1000001", SatuanSampah.KG))
        assertEquals("Harga maksimal Rp1.000.000/L", validasiHarga("1000001", SatuanSampah.LITER))
    }

    @Test
    fun pesanJumlahTidakValidMenyebutSatuanItem() {
        val kg = SatuanSampah.KG
        val liter = SatuanSampah.LITER
        assertEquals("Jumlah harus lebih dari 0 dan maksimal 100 kg.", pesanJumlahTidakValid(listOf(kg, kg)))
        assertEquals("Jumlah harus lebih dari 0 dan maksimal 100 L.", pesanJumlahTidakValid(listOf(liter)))
        assertEquals("Jumlah harus lebih dari 0 dan maksimal 100 kg atau 100 L.", pesanJumlahTidakValid(listOf(kg, liter)))
    }

    @Test
    fun setoranTercatatDiStatistikHarian() = runBlocking {
        val repo = FakeTransaksiRepository(sekarang = { sekarang })
        repo.catatSetoran(
            DummyData.nasabah, 7_750, listOf(ItemSetor("k-01", 1.5, 1.5), ItemSetor("k-02", 1.0, 1.0)),
            "bs-01", "Budi", "Setor",
        )
        val hariIni = LocalDate.of(2026, 11, 20)
        val stat = statHarian(repo.setoranUnit("bs-01", hariIni).first(), "bs-01", hariIni)
        assertEquals(1, stat.jumlahSetoran)
        assertEquals(2.5, stat.totalKg, 0.001)
        assertEquals(7_750L, stat.totalRupiah)
        // Unit lain tidak ikut terhitung
        assertEquals(0, statHarian(repo.setoranUnit("bs-02", hariIni).first(), "bs-02", hariIni).jumlahSetoran)
    }

    @Test
    fun statistikHarianMemisahkanKgDanLiter() = runBlocking {
        val repo = FakeTransaksiRepository(sekarang = { sekarang })
        repo.catatSetoran(
            DummyData.nasabah, 11_250, listOf(ItemSetor("k-01", 1.5, 1.5), ItemSetor("k-06", 1.0, 1.5)),
            "bs-01", "Budi", "Setor",
        )
        val hariIni = LocalDate.of(2026, 11, 20)
        val stat = statHarian(repo.setoranUnit("bs-01", hariIni).first(), "bs-01", hariIni)
        assertEquals(1.5, stat.totalKg, 0.001)
        assertEquals(1.5, stat.totalLiter, 0.001)
    }

    @Test
    fun setujuiDanTolakHanyaUntukPengajuanMenunggu() = runBlocking {
        val users = FakeUserRepository()
        val repo = FakeTransaksiRepository(users, sekarang = { sekarang })
        val bank = DummyData.bankSampah.first()
        repo.ajukan(DummyData.nasabah, 10_000, bank)
        repo.ajukan(DummyData.nasabah, 15_000, bank)
        val (a, b) = repo.daftarMenunggu().first().sortedBy { it.nominal }
        assertEquals(DummyData.nasabah.nama, pengajuanMenunggu(listOf(a), listOf(bank)).single().namaNasabah)

        repo.setujui(a.id, DummyData.petugas)
        assertEquals(DummyData.nasabah.saldo - 10_000, users.getUser(DummyData.nasabah.id)!!.saldo)
        gagalDengan("Pengajuan sudah diproses petugas lain") { repo.setujui(a.id, DummyData.petugas) } // tidak dua kali

        repo.tolak(b.id, DummyData.petugas, "Kas kosong")
        val ditolak = repo.pengajuanSaya(DummyData.nasabah.id).first().first { it.id == b.id }
        assertEquals(StatusTransaksi.DITOLAK, ditolak.status)
        assertEquals("Kas kosong", ditolak.alasanDitolak)
        assertEquals(0, pengajuanMenunggu(repo.daftarMenunggu().first(), emptyList()).size)
    }

    @Test
    fun setujuiGagalJikaSaldoNasabahTidakCukup() = runBlocking {
        val users = FakeUserRepository()
        val repo = FakeTransaksiRepository(users, sekarang = { sekarang })
        repo.ajukan(DummyData.nasabah, DummyData.nasabah.saldo + 1, DummyData.bankSampah.first())
        val t = repo.daftarMenunggu().first().single()

        gagalDengan("Saldo nasabah tidak mencukupi") { repo.setujui(t.id, DummyData.petugas) }
        assertEquals(DummyData.nasabah.saldo, users.getUser(DummyData.nasabah.id)!!.saldo)
        assertEquals(StatusTransaksi.MENUNGGU_VALIDASI, repo.daftarMenunggu().first().single().status)
    }

    @Test
    fun saldoNasabahBerubah() = runBlocking {
        val users = FakeUserRepository()
        users.ubahSaldo("u-001", 7_750, 2.5)
        users.ubahSaldo("u-001", -10_000)
        val u = users.getUser("u-001")!!
        assertEquals(43_250L, u.saldo)
        assertEquals(14.9, u.totalKg, 0.001)
    }

    @Test
    fun simpanHargaMengubahKatalog() = runBlocking {
        val repo = FakeKategoriRepository()
        repo.simpanHarga("bs-01", mapOf("k-01" to 3_000L))
        assertEquals(3_000L, repo.kategori("bs-01").first().first { it.id == "k-01" }.hargaPerKg)
        assertEquals(3_000L, repo.kategori(null).first().first { it.id == "k-01" }.hargaPerKg)
    }

    private suspend fun gagalDengan(pesan: String, blok: suspend () -> Unit) {
        try {
            blok()
            fail("Seharusnya gagal: $pesan")
        } catch (e: OperasiGagalException) {
            assertEquals(pesan, e.message)
        }
    }
}
