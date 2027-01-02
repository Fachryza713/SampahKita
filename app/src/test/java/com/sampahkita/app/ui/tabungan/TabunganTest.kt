package com.sampahkita.app.ui.tabungan

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.repository.nilaiItem
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class TabunganTest {

    @Test
    fun transaksiDikelompokkanPerBulanTerbaruDulu() {
        val kelompok = kelompokkanPerBulan(DummyData.transaksi)
        assertEquals(
            listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9)),
            kelompok.map { it.bulan },
        )
        assertEquals(listOf(3, 4, 1), kelompok.map { it.transaksi.size })
    }

    @Test
    fun jumlahSetoranBulanIniHanyaMenghitungSetor() {
        assertEquals(2, jumlahSetoranBulan(DummyData.transaksi, YearMonth.of(2026, 11)))
        assertEquals(0, jumlahSetoranBulan(DummyData.transaksi, YearMonth.of(2026, 12)))
    }

    @Test
    fun filterSetorDanPencairan() {
        val state = TabunganUiState(semua = DummyData.transaksi, filter = FilterTabungan.PENCAIRAN)
        val hasil = state.kelompok.flatMap { it.transaksi }
        assertEquals(2, hasil.size)
        assertEquals(true, hasil.all { it.jenis == JenisTransaksi.PENCAIRAN })
    }

    @Test
    fun dataDummyKonsistenDenganSaldo() {
        val setor = DummyData.transaksi.filter { it.jenis == JenisTransaksi.SETOR }.sumOf { it.nominal }
        val cair = DummyData.transaksi.filter { it.jenis == JenisTransaksi.PENCAIRAN }.sumOf { it.nominal }
        assertEquals(DummyData.nasabah.saldo, setor - cair)
        // Subtotal per item dijumlahkan = nominal setoran.
        DummyData.transaksi.filter { it.jenis == JenisTransaksi.SETOR }.forEach { t ->
            assertEquals(t.id, t.nominal, t.rincian.sumOf { it.subtotal ?: 0 })
        }
    }

    @Test
    fun rupiahPerItemMemakaiSubtotalTersimpan() {
        val item = ItemSetor("k-06", 1.65, beratAktualKg = 1.65, subtotal = 7_500)
        assertEquals(7_500L, nilaiItem(item, hargaSekarang = 6_000))
        // Data tanpa subtotal: harga sekarang × jumlah.
        assertEquals(9_900L, nilaiItem(item.copy(subtotal = null), hargaSekarang = 6_000))
    }
}
