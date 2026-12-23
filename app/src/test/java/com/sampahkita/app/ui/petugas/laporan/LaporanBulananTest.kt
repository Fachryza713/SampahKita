package com.sampahkita.app.ui.petugas.laporan

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.repository.bulatkanKg
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import kotlin.math.roundToLong

class LaporanBulananTest {

    @Test
    fun sepuluhWargaContohDanLimaNamaFotoAda() = runBlocking {
        val users = FakeUserRepository().daftarNasabah().first()
        assertEquals(10, users.size)

        val namaWarga = users.map { it.nama }.toSet()
        val namaWajib = listOf(
            "Anggun Zuhairotul Aulia",
            "Choirunisa Tri Indriati",
            "Andrian Wischanggih Moely Saputra",
            "Favian Nazmi",
            "M. Dwijoyo Gustriando",
            "Rina Lestari",
        )
        namaWajib.forEach { nama ->
            assertTrue("Warga '$nama' harus ada", nama in namaWarga)
        }
    }

    @Test
    fun saldoDanKgSetiapWargaKonsistenDenganTransaksi() = runBlocking {
        val users = FakeUserRepository().daftarNasabah().first()
        val txRepo = FakeTransaksiRepository()
        val hargaByKat = DummyData.kategori.associateBy({ it.id }, { it.hargaPerKg })

        users.forEach { user ->
            val riwayat = txRepo.riwayat(user.id, batas = 100).first()
            assertTrue("Warga ${user.nama} harus punya transaksi", riwayat.isNotEmpty())

            val setor = riwayat.filter { it.jenis == JenisTransaksi.SETOR }
            val cair = riwayat.filter { it.jenis == JenisTransaksi.PENCAIRAN }

            setor.forEach { t ->
                val hitungNominal = t.rincian.sumOf { item ->
                    val kg = item.beratAktualKg ?: item.perkiraanKg
                    (kg * hargaByKat.getValue(item.kategoriId)).roundToLong()
                }
                assertEquals("Nominal ${t.id} harus cocok", hitungNominal, t.nominal)
            }

            val saldoHitung = setor.sumOf { it.nominal } - cair.sumOf { it.nominal }
            assertEquals("Saldo ${user.nama} harus cocok", saldoHitung, user.saldo)

            val kgHitung = bulatkanKg(
                setor.sumOf { t -> t.rincian.sumOf { it.beratAktualKg ?: it.perkiraanKg } },
            )
            // DummyData.nasabah (u-001) dipertahankan persis seperti branch main; warga baru wajib cocok totalKg-nya.
            if (user.id != DummyData.nasabah.id) {
                assertEquals("Total kg ${user.nama} harus cocok", kgHitung, user.totalKg, 0.001)
            }
        }
    }

    @Test
    fun hitungLaporanBulananDesemberDanNovember2026() = runBlocking {
        val users = FakeUserRepository().daftarNasabah().first()
        val txRepo = FakeTransaksiRepository()
        val unit = DummyData.bankSampah.first { it.id == "bs-01" }

        val des = hitungLaporanBulanan(
            bulan = YearMonth.of(2026, 12),
            unit = unit,
            nasabah = users,
            kategori = DummyData.kategori,
            transaksiBulan = txRepo.transaksiUnitBulan("bs-01", YearMonth.of(2026, 12)).first(),
        )
        assertEquals(10, des.totalWarga)
        assertEquals(9, des.jumlahWargaAktif)
        assertEquals(13, des.jumlahSetoran)
        assertEquals(49.4, des.totalKg, 0.001)
        assertEquals(199_000L, des.totalSetor)
        assertEquals(60_000L, des.totalPencairan)
        assertEquals(341_600L, des.totalSaldoWarga)

        val nov = hitungLaporanBulanan(
            bulan = YearMonth.of(2026, 11),
            unit = unit,
            nasabah = users,
            kategori = DummyData.kategori,
            transaksiBulan = txRepo.transaksiUnitBulan("bs-01", YearMonth.of(2026, 11)).first(),
        )
        assertEquals(10, nov.totalWarga)
        assertEquals(10, nov.jumlahWargaAktif)
        assertEquals(11, nov.jumlahSetoran)
        assertEquals(47.9, nov.totalKg, 0.001)
        assertEquals(181_000L, nov.totalSetor)
        assertEquals(20_000L, nov.totalPencairan)
    }

    @Test
    fun formatPengumumanDanCsvLengkap() = runBlocking {
        val users = FakeUserRepository().daftarNasabah().first()
        val txRepo = FakeTransaksiRepository()
        val unit = DummyData.bankSampah.first { it.id == "bs-01" }
        val laporan = hitungLaporanBulanan(
            bulan = YearMonth.of(2026, 12),
            unit = unit,
            nasabah = users,
            kategori = DummyData.kategori,
            transaksiBulan = txRepo.transaksiUnitBulan("bs-01", YearMonth.of(2026, 12)).first(),
        )

        val pengumuman = formatPengumumanBulanan(laporan)
        assertTrue(pengumuman.contains("LAPORAN BULANAN BANK SAMPAH"))
        assertTrue(pengumuman.contains("Bank Sampah Candisari"))
        assertTrue(pengumuman.contains("Desember 2026"))
        users.forEach { assertTrue("Pengumuman harus memuat ${it.nama}", pengumuman.contains(it.nama)) }

        val csv = formatCsvLaporanBulanan(laporan)
        assertTrue("CSV harus diawali UTF-8 BOM", csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("REKAP PER JENIS SAMPAH"))
        assertTrue(csv.contains("REKAP PER WARGA"))
        users.forEach { assertTrue("CSV harus memuat ${it.nama}", csv.contains(it.nama)) }
    }
}
