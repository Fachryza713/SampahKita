package com.sampahkita.app.domain

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RekapSetoranTest {

    private var nomor = 0

    private fun item(id: String, jumlah: Double, subtotal: Long) =
        ItemSetor(id, perkiraanKg = 9.0, beratAktualKg = jumlah, subtotal = subtotal)

    private fun setor(
        vararg items: ItemSetor,
        userId: String = "u-1",
        nama: String = "Siti",
        tanggal: String = "2026-12-05 10:00",
        jenis: JenisTransaksi = JenisTransaksi.SETOR,
        status: StatusTransaksi = StatusTransaksi.BERHASIL,
    ) = Transaksi(
        id = "t-${nomor++}",
        jenis = jenis,
        nominal = items.sumOf { it.subtotal ?: 0 },
        keterangan = "",
        tanggal = tanggal,
        status = status,
        rincian = items.toList(),
        nasabahId = userId,
        nasabahNama = nama,
    )

    @Test
    fun kgDanLiterTidakTercampur() {
        val rekap = hitungRekap(
            listOf(
                setor(item("k-01", 1.5, 3_750), item("k-06", 2.0, 10_000)),
                setor(item("k-02", 2.3, 9_200), item("k-01", 1.0, 2_500)),
            ),
        )
        assertEquals(2, rekap.jumlahSetoran)
        assertEquals(4.8, rekap.totalKg, 0.0)
        assertEquals(2.0, rekap.totalLiter, 0.0)
        assertEquals(25_450L, rekap.totalRupiah)
        assertEquals(
            listOf(
                RekapKategori("k-01", SatuanSampah.KG, 2.5, 6_250),
                RekapKategori("k-02", SatuanSampah.KG, 2.3, 9_200),
            ),
            rekap.kategoriKg,
        )
        assertEquals(listOf(RekapKategori("k-06", SatuanSampah.LITER, 2.0, 10_000)), rekap.kategoriLiter)
    }

    /** Harga berubah di tengah bulan: yang dijumlahkan rupiah yang benar-benar dibayarkan. */
    @Test
    fun rupiahKategoriDariSubtotalTersimpan() {
        val rekap = hitungRekap(listOf(setor(item("k-01", 1.0, 2_500)), setor(item("k-01", 1.0, 3_000))))
        assertEquals(5_500L, rekap.kategoriKg.single().rupiah)
    }

    @Test
    fun hanyaSetoranBerhasilYangDihitung() {
        val rekap = hitungRekap(
            listOf(
                setor(item("k-01", 1.0, 2_500)),
                setor(item("k-01", 5.0, 9_999), status = StatusTransaksi.DITOLAK),
                setor(item("k-01", 5.0, 9_999), jenis = JenisTransaksi.PENCAIRAN),
            ),
        )
        assertEquals(1, rekap.jumlahSetoran)
        assertEquals(1.0, rekap.totalKg, 0.0)
        assertEquals(2_500L, rekap.totalRupiah)
    }

    @Test
    fun kategoriNolTidakIkut() {
        val rekap = hitungRekap(listOf(setor(item("k-01", 0.0, 0), item("k-02", 1.0, 4_000), item("k-06", 0.0, 0))))
        assertEquals(listOf("k-02"), rekap.kategoriKg.map { it.kategoriId })
        assertTrue(rekap.kategoriLiter.isEmpty())
    }

    @Test
    fun urutanKategoriTetapWalauJumlahnyaBerbeda() {
        val rekap = hitungRekap(listOf(setor(item("k-05", 9.0, 1), item("k-02", 1.0, 1), item("k-01", 3.0, 1))))
        assertEquals(listOf("k-01", "k-02", "k-05"), rekap.kategoriKg.map { it.kategoriId })
    }

    @Test
    fun periodeKosong() {
        val rekap = hitungRekap(emptyList())
        assertEquals(RekapSetoran(), rekap)
        assertTrue(rekap.kosong)
        assertTrue(rekapPerNasabah(emptyList()).isEmpty())
    }

    @Test
    fun periodeHanyaMinyak() {
        val rekap = hitungRekap(listOf(setor(item("k-06", 2.0, 10_000))))
        assertTrue(rekap.kategoriKg.isEmpty())
        assertEquals(0.0, rekap.totalKg, 0.0)
        assertEquals(2.0, rekap.totalLiter, 0.0)
        assertTrue(!rekap.kosong)
    }

    // ---------- Per nasabah ----------

    @Test
    fun namaSamaTetapTerpisah() {
        val nasabah = rekapPerNasabah(
            listOf(
                setor(item("k-01", 1.0, 2_500), userId = "u-1", nama = "Siti"),
                setor(item("k-01", 2.0, 5_000), userId = "u-2", nama = "Siti"),
            ),
        )
        assertEquals(listOf("u-2", "u-1"), nasabah.map { it.userId })
        assertEquals(listOf("Siti", "Siti"), nasabah.map { it.nama })
        assertEquals(listOf(2.0, 1.0), nasabah.map { it.rekap.totalKg })
    }

    @Test
    fun gantiNamaTetapSatuBarisDenganNamaTerbaru() {
        val lama = setor(item("k-01", 1.0, 2_500), nama = "Siti", tanggal = "2026-12-01 08:00")
        val baru = setor(item("k-02", 2.0, 8_000), nama = "Siti Aminah", tanggal = "2026-12-20 08:00")
        for (urutan in listOf(listOf(lama, baru), listOf(baru, lama))) {
            val satu = rekapPerNasabah(urutan).single()
            assertEquals("Siti Aminah", satu.nama)
            assertEquals(2, satu.rekap.jumlahSetoran)
            assertEquals(3.0, satu.rekap.totalKg, 0.0)
        }
    }

    @Test
    fun urutDariKgTerbesarLaluLiter() {
        val nasabah = rekapPerNasabah(
            listOf(
                setor(item("k-06", 1.0, 1), userId = "minyak-1"),
                setor(item("k-01", 2.0, 1), userId = "kg-2"),
                setor(item("k-06", 9.0, 1), userId = "minyak-9"),
                setor(item("k-01", 2.0, 1), item("k-06", 1.0, 1), userId = "kg-2-minyak"),
                setor(item("k-01", 6.0, 1), userId = "kg-6"),
            ),
        )
        assertEquals(listOf("kg-6", "kg-2-minyak", "kg-2", "minyak-9", "minyak-1"), nasabah.map { it.userId })
    }
}
