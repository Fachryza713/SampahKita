package com.sampahkita.app.data.dummy

import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JamBukaTutup
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.subtotal
import java.time.LocalTime
import kotlin.math.roundToLong

/** Akun demo beserta password-nya (hanya untuk simulasi, tanpa backend). */
data class AkunDemo(val user: User, val password: String)

// Data contoh untuk mode data palsu, test, dan data awal Firestore (SeedData).
object DummyData {

    // Akun nasabah demo.
    val nasabah = User(
        id = "u-001",
        nama = "Rina Lestari",
        username = "nasabah",
        email = "nasabah@sampahkita.id",
        role = Role.NASABAH,
        saldo = 45_500,
        totalKg = 12.4,
        totalLiter = 1.5,
    )

    val petugas = User(
        id = "u-002",
        nama = "Budi Santoso",
        username = "petugas",
        email = "petugas@sampahkita.id",
        role = Role.PETUGAS,
        saldo = 0,
        totalKg = 0.0,
        bankSampahId = "bs-01",
    )

    val akun: List<AkunDemo> = listOf(
        AkunDemo(nasabah, "123456"),
        AkunDemo(petugas, "123456"),
    )

    /**
     * Bank Sampah nyata di Sleman, Kota Yogyakarta, dan Bantul. Harus sama dengan
     * tools/seed-petugas/bank-sampah.json (dicek di FirestoreMapperTest). ID tetap bs-01 s.d. bs-04
     * agar tiket, transaksi, harga, dan akun petugas yang sudah ada tetap terhubung.
     */
    val bankSampah: List<BankSampah> = listOf(
        BankSampah(
            id = "bs-01",
            nama = "Bank Sampah Candisari",
            alamat = "Candisari RT.07/RW.10, Candi Karang, Sardonoharjo, Ngaglik, Sleman 55581",
            lat = -7.7003903,
            lng = 110.4173934,
            jamOperasional = mapOf(HariOperasional.MINGGU to jam("09:00", "11:00")),
            jamPerkiraan = false,
            kontak = "0889-8044-3255",
        ),
        BankSampah(
            id = "bs-02",
            nama = "Bank Sampah Wimalandaru",
            alamat = "Jl. Sanca, Karang Gayam, Caturtunggal, Depok, Sleman 55281",
            lat = -7.7632787,
            lng = 110.3872250,
            jamOperasional = seninSampaiSabtu("08:00", "15:00"),
            jamPerkiraan = true,
            kontak = "0811-1202-178",
        ),
        BankSampah(
            id = "bs-03",
            nama = "Bank Sampah Gemah Ripah Bantul",
            alamat = "Jl. Urip Sumoharjo / Jl. Badegan RT 12, Bejen, Bantul 55711",
            lat = -7.8945921,
            lng = 110.3292829,
            jamOperasional = seninSampaiSabtu("09:00", "16:00"),
            jamPerkiraan = false,
            kontak = "0812-2756-871",
        ),
        BankSampah(
            id = "bs-04",
            nama = "Bank Sampah Surolaras",
            alamat = "Jl. Suronatan Blok NG-2/51, Notoprajan, Ngampilan, Kota Yogyakarta 55262",
            lat = -7.8027437,
            lng = 110.3597272,
            jamOperasional = seninSampaiSabtu("08:00", "15:00"),
            jamPerkiraan = true,
            kontak = null,
        ),
    )

    val kategori: List<KategoriSampah> = listOf(
        KategoriSampah("k-01", "Kardus", 2_500, "kardus"),
        KategoriSampah("k-02", "Botol PET", 4_000, "botol"),
        KategoriSampah("k-03", "Gelas Plastik", 3_500, "gelas"),
        KategoriSampah("k-04", "Kertas HVS", 2_000, "kertas"),
        KategoriSampah("k-05", "Kaleng Aluminium", 12_000, "kaleng"),
        KategoriSampah("k-06", "Minyak Jelantah", 5_000, "minyak", SatuanSampah.LITER),
    )

    /** Faktor pengali harga per Bank Sampah (harga dasar = [kategori]). */
    val faktorHargaBank: Map<String, Double> = mapOf(
        "bs-01" to 1.00,
        "bs-02" to 1.05,
        "bs-03" to 0.95,
        "bs-04" to 1.10,
    )

    /** Harga per satuan (kg/liter) di satu Bank Sampah: harga dasar × faktor bank, dibulatkan ke kelipatan Rp50. */
    fun hargaDiBank(hargaDasar: Long, bankSampahId: String?): Long {
        val faktor = bankSampahId?.let { faktorHargaBank[it] } ?: 1.0
        return (hargaDasar * faktor / 50).roundToLong() * 50
    }

    /**
     * Riwayat transaksi nasabah demo, urut dari yang terbaru.
     * Nominal setor = jumlah × harga dasar [kategori]; total setor − pencairan = saldo 45.500.
     */
    val transaksi: List<Transaksi> = listOf(
        Transaksi(
            "t-008", JenisTransaksi.SETOR, 9_500, "Setor Botol PET 1,5 kg & Kardus 1,4 kg", "2026-11-18 10:15",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-02", 1.5), berat("k-01", 1.4)),
            petugas = petugas.nama, bankSampahId = "bs-01",
        ),
        Transaksi(
            "t-007", JenisTransaksi.PENCAIRAN, 20_000, "Pencairan tunai di Bank Sampah Candisari", "2026-11-12 13:40",
            StatusTransaksi.BERHASIL, petugas = petugas.nama, bankSampahId = "bs-01",
        ),
        Transaksi(
            "t-006", JenisTransaksi.SETOR, 14_400, "Setor Kaleng Aluminium 1,2 kg", "2026-11-05 09:05",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-05", 1.2)),
            petugas = petugas.nama, bankSampahId = "bs-01",
        ),
        Transaksi(
            "t-005", JenisTransaksi.SETOR, 7_500, "Setor Minyak Jelantah 1,5 L", "2026-10-27 15:20",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-06", 1.5)),
            petugas = "Sri Wahyuni", bankSampahId = "bs-02",
        ),
        Transaksi(
            "t-004", JenisTransaksi.PENCAIRAN, 15_000, "Pencairan tunai di Bank Sampah Wimalandaru", "2026-10-20 11:00",
            StatusTransaksi.BERHASIL, petugas = "Sri Wahyuni", bankSampahId = "bs-02",
        ),
        Transaksi(
            "t-003", JenisTransaksi.SETOR, 10_000, "Setor Kertas HVS 3,0 kg & Kardus 1,6 kg", "2026-10-14 08:45",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-04", 3.0), berat("k-01", 1.6)),
            petugas = petugas.nama, bankSampahId = "bs-01",
        ),
        Transaksi(
            "t-002", JenisTransaksi.SETOR, 24_600, "Setor Gelas Plastik 2,0 kg & Botol PET 4,4 kg", "2026-10-02 16:10",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-03", 2.0), berat("k-02", 4.4)),
            petugas = petugas.nama, bankSampahId = "bs-01",
        ),
        Transaksi(
            "t-001", JenisTransaksi.SETOR, 14_500, "Setor Kardus 5,8 kg", "2026-09-25 10:30",
            StatusTransaksi.BERHASIL, rincian = listOf(berat("k-01", 5.8)),
            petugas = "Sri Wahyuni", bankSampahId = "bs-02",
        ),
    )

    /** Item hasil timbangan (perkiraan = aktual) dalam satuan kategorinya, dengan harga dasar. */
    private fun berat(kategoriId: String, jumlah: Double): ItemSetor {
        val k = kategori.first { it.id == kategoriId }
        return ItemSetor(kategoriId, jumlah, jumlah, k.satuan, subtotal(jumlah, k.hargaPerKg))
    }

    // "08:00", "15:00" menjadi jam buka dan jam tutup.
    private fun jam(buka: String, tutup: String) = JamBukaTutup(LocalTime.parse(buka), LocalTime.parse(tutup))

    // Jadwal dengan jam yang sama Senin sampai Sabtu; Minggu tutup.
    private fun seninSampaiSabtu(buka: String, tutup: String): Map<HariOperasional, JamBukaTutup> =
        (HariOperasional.entries - HariOperasional.MINGGU).associateWith { jam(buka, tutup) }
}
