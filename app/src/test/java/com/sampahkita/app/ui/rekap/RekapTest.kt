package com.sampahkita.app.ui.rekap

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.SavedStateHandle
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.domain.PeriodeRekap
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.navigation.bolehBuka
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.theme.WarnaKategoriGelap
import com.sampahkita.app.ui.theme.WarnaKategoriTerang
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RekapTest {

    private val hariIni = LocalDate.of(2027, 2, 15)
    private val rentang = PeriodeRekap.Rentang(LocalDate.of(2027, 1, 13), LocalDate.of(2027, 2, 9))

    // ---------- Judul periode ----------

    @Test
    fun judulBulanMemakaiBahasaIndonesia() {
        assertEquals("Desember 2026", judulPeriode(PeriodeRekap.Bulanan(YearMonth.of(2026, 12))))
        assertEquals("Agustus 2026", judulPeriode(PeriodeRekap.Bulanan(YearMonth.of(2026, 8))))
    }

    @Test
    fun judulRentangMenulisTahunSekaliJikaSama() {
        assertEquals("13 Januari - 9 Februari 2027", judulPeriode(rentang))
        assertEquals(
            "28 Desember 2026 - 9 Januari 2027",
            judulPeriode(PeriodeRekap.Rentang(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 9))),
        )
        assertEquals("13 Januari 2027", judulPeriode(PeriodeRekap.Rentang(rentang.mulai, rentang.mulai)))
    }

    // ---------- Pilihan periode ----------

    @Test
    fun bawaanBulanBerjalanDanTidakBisaMajuKeMasaDepan() {
        val pengatur = PengaturPeriode(SavedStateHandle()) { hariIni }
        assertEquals(PeriodeRekap.Bulanan(YearMonth.of(2027, 2)), pengatur.pilihan.value.aktif)
        pengatur.geserBulan(1)
        assertEquals(YearMonth.of(2027, 2), pengatur.pilihan.value.bulan)
        pengatur.geserBulan(-2)
        assertEquals(YearMonth.of(2026, 12), pengatur.pilihan.value.bulan)
        pengatur.pilihBulan(YearMonth.of(2027, 3))
        assertEquals(YearMonth.of(2026, 12), pengatur.pilihan.value.bulan)
    }

    @Test
    fun pilihanTersimpanDiSavedStateHandle() {
        val handle = SavedStateHandle()
        PengaturPeriode(handle) { hariIni }.apply {
            pilihBulan(YearMonth.of(2026, 11))
            terapkanRentang(rentang.mulai, rentang.selesai)
        }
        val dipulihkan = PengaturPeriode(handle) { hariIni }
        assertEquals(rentang, dipulihkan.pilihan.value.aktif)
        // Kembali ke Bulanan: bulan yang tadi dipilih masih ada, begitu juga rentangnya.
        dipulihkan.pakaiBulanan()
        assertEquals(PeriodeRekap.Bulanan(YearMonth.of(2026, 11)), dipulihkan.pilihan.value.aktif)
        assertTrue(dipulihkan.pakaiRentangTersimpan())
        assertEquals(rentang, dipulihkan.pilihan.value.aktif)
    }

    @Test
    fun rentangTidakValidDiabaikan() {
        val pengatur = PengaturPeriode(SavedStateHandle()) { hariIni }
        assertFalse(pengatur.pakaiRentangTersimpan())
        pengatur.terapkanRentang(hariIni.minusDays(366), hariIni)
        pengatur.terapkanRentang(hariIni, hariIni.plusDays(1))
        assertEquals(ModePeriode.BULANAN, pengatur.pilihan.value.mode)
    }

    // ---------- Aliran data ----------

    /** Ganti periode: listener lama dilepas, hanya periode aktif yang dimuat. */
    @Test
    fun gantiPeriodeMelepasListenerLama() = runBlocking {
        val aktif = mutableListOf<PeriodeRekap>()
        val riwayat = mutableListOf<PeriodeRekap>()
        val dimuat = Channel<PeriodeRekap>(Channel.UNLIMITED)
        val sumber: (PeriodeRekap) -> Flow<List<Transaksi>> = { p ->
            flow {
                synchronized(aktif) { aktif += p; riwayat += p }
                try {
                    emit(DummyData.transaksi)
                    awaitCancellation()
                } finally {
                    synchronized(aktif) { aktif -= p }
                }
            }
        }
        val pengatur = PengaturPeriode(SavedStateHandle()) { hariIni }
        val job = launch {
            alurRekap(pengatur.pilihan, sumber, flowOf(DummyData.kategori)) { hariIni }.collect {
                if (it.isi is UiState.Success) dimuat.send(it.pilihan.aktif)
            }
        }
        withTimeout(5_000) {
            assertEquals(PeriodeRekap.Bulanan(YearMonth.of(2027, 2)), dimuat.receive())
            pengatur.geserBulan(-1)
            val januari = PeriodeRekap.Bulanan(YearMonth.of(2027, 1))
            assertEquals(januari, dimuat.receive())
            synchronized(aktif) {
                assertEquals(listOf<PeriodeRekap>(januari), aktif)
                assertEquals(2, riwayat.size)
            }
        }
        job.cancel()
    }

    @Test
    fun periodeTanpaSetoranKosong() = runBlocking {
        val pilihan = PilihanPeriode(ModePeriode.BULANAN, YearMonth.of(2027, 2))
        val state = alurRekap(MutableStateFlow(pilihan), { flowOf(emptyList()) }, flowOf(DummyData.kategori)) { hariIni }
            .first { it.isi !is UiState.Loading }
        assertEquals(UiState.Empty, state.isi)
        assertNull(state.isi.dataOrNull())
    }

    @Test
    fun repositoryMenyaringMenurutRentangDanPemilik() = runBlocking {
        val repo = FakeTransaksiRepository()
        val mulai = LocalDate.of(2026, 10, 2)
        val selesai = LocalDate.of(2026, 11, 5)
        assertEquals(
            listOf("t-006", "t-005", "t-003", "t-002"),
            repo.setoranNasabah(DummyData.nasabah.id, mulai, selesai).first().map { it.id },
        )
        assertTrue(repo.setoranNasabah("orang-lain", mulai, selesai).first().isEmpty())
        // Unit: hanya setoran di unit itu.
        val unit = repo.setoranUnit("bs-02", mulai, selesai).first()
        assertTrue(unit.isNotEmpty() && unit.all { it.bankSampahId == "bs-02" })
    }

    // ---------- Donat ----------

    @Test
    fun potonganDonatMenutupLingkaranDenganCelah() {
        val potongan = potonganDonat(listOf(1.0, 1.0, 2.0), celah = 4f)
        assertEquals(3, potongan.size)
        assertEquals(360f - 3 * 4f, potongan.map { it.sapuan }.sum(), 0.01f)
        assertEquals(potongan[0].sapuan * 2, potongan[2].sapuan, 0.01f)
    }

    @Test
    fun satuKategoriCincinPenuhTanpaCelah() {
        assertEquals(360f, potonganDonat(listOf(3.0), celah = 4f).single().sapuan, 0f)
        assertTrue(potonganDonat(emptyList(), celah = 4f).isEmpty())
    }

    @Test
    fun potonganKecilTetapTerlihat() {
        val potongan = potonganDonat(listOf(1_000.0, 0.5), celah = 2f)
        assertTrue(potongan[1].sapuan >= SAPUAN_MINIMUM)
        assertEquals(356f, potongan.map { it.sapuan }.sum(), 0.01f)
    }

    /** Potongan pertama mulai dari atas (pukul 12), searah jarum jam. */
    @Test
    fun ketukanMengenaiPotonganYangBenar() {
        val potongan = potonganDonat(listOf(1.0, 1.0, 2.0), celah = 4f)
        val r = 80f
        fun ketuk(dx: Float, dy: Float) = potonganDiTitik(potongan, dx, dy, radiusDalam = 58f, radiusLuar = r)
        assertEquals(0, ketuk(50f, -50f)) // kanan atas
        assertEquals(1, ketuk(50f, 50f)) // kanan bawah
        assertEquals(2, ketuk(-70f, 0f)) // kiri
        assertEquals(0, ketuk(0.5f, -70f)) // celah di pukul 12 ikut potongan terdekat
        assertNull(ketuk(0f, 0f)) // tengah
        assertNull(ketuk(100f, 0f)) // luar cincin
    }

    @Test
    fun deskripsiDonatMenyebutSetiapJenis() {
        val bagian = listOf(
            BagianDonat("k-01", "Kardus", 2.5, 6_250, Color.Red),
            BagianDonat("k-02", "Botol PET", 1.0, 4_000, Color.Blue),
        )
        assertEquals("Grafik donat. Kardus 2,5 kg, Botol PET 1,0 kg. Total 3,5 kg.", deskripsiDonat(bagian, 3.5))
    }

    // ---------- Warna & akses ----------

    @Test
    fun warnaKategoriPersisSesuaiSpek() {
        val terang = listOf(0xFF803E00, 0xFF0246BF, 0xFFAB0076, 0xFF009797, 0xFF9065FC, 0xFFB07F04)
        val gelap = listOf(0xFFCD4600, 0xFF1FA4FC, 0xFFE868B3, 0xFF1A8663, 0xFF8856E5, 0xFFB69D24)
        DummyData.kategori.forEachIndexed { i, k ->
            assertEquals(Color(terang[i]), WarnaKategoriTerang[k.id])
            assertEquals(Color(gelap[i]), WarnaKategoriGelap[k.id])
        }
        assertNull(WarnaKategoriTerang["k-99"])
    }

    @Test
    fun rekapHanyaUntukPerannya() {
        assertTrue(bolehBuka(Screen.Rekap.route, Role.NASABAH))
        assertFalse(bolehBuka(Screen.Rekap.route, Role.PETUGAS))
        assertTrue(bolehBuka(Screen.RekapPetugas.route, Role.PETUGAS))
        assertFalse(bolehBuka(Screen.RekapPetugas.route, Role.NASABAH))
        assertTrue(bolehBuka(Screen.Profil.route, Role.PETUGAS))
    }
}
