package com.sampahkita.app.data.dummy

import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JamBukaTutup
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import java.time.LocalTime
import kotlin.math.roundToLong

/** Akun demo beserta password-nya (hanya untuk simulasi, tanpa backend). */
data class AkunDemo(val user: User, val password: String)

object DummyData {

    val nasabah = User(
        id = "u-001",
        nama = "Rina Lestari",
        username = "nasabah",
        email = "nasabah@sampahkita.id",
        role = Role.NASABAH,
        saldo = 45_500,
        totalKg = 12.4,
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

    val wargaTambahan: List<User> = listOf(
        User(
            id = "u-003",
            nama = "Anggun Zuhairotul Aulia",
            username = "anggun",
            email = "anggun@sampahkita.id",
            role = Role.NASABAH,
            saldo = 27_500,
            totalKg = 10.5,
            noHp = "081234560101",
        ),
        User(
            id = "u-004",
            nama = "Choirunisa Tri Indriati",
            username = "choirunisa",
            email = "choirunisa@sampahkita.id",
            role = Role.NASABAH,
            saldo = 44_600,
            totalKg = 13.1,
            noHp = "081234560102",
        ),
        User(
            id = "u-005",
            nama = "Andrian Wischanggih Moely Saputra",
            username = "andrian",
            email = "andrian@sampahkita.id",
            role = Role.NASABAH,
            saldo = 23_000,
            totalKg = 7.9,
            noHp = "081234560103",
        ),
        User(
            id = "u-006",
            nama = "Favian Nazmi",
            username = "favian",
            email = "favian@sampahkita.id",
            role = Role.NASABAH,
            saldo = 53_000,
            totalKg = 13.7,
            noHp = "081234560104",
        ),
        User(
            id = "u-007",
            nama = "M. Dwijoyo Gustriando",
            username = "dwijoyo",
            email = "dwijoyo@sampahkita.id",
            role = Role.NASABAH,
            saldo = 27_000,
            totalKg = 10.9,
            noHp = "081234560105",
        ),
        User(
            id = "u-008",
            nama = "Siti Aminah",
            username = "siti",
            email = "siti@sampahkita.id",
            role = Role.NASABAH,
            saldo = 31_000,
            totalKg = 8.9,
            noHp = "081234560106",
        ),
        User(
            id = "u-009",
            nama = "Hendra Wijaya",
            username = "hendra",
            email = "hendra@sampahkita.id",
            role = Role.NASABAH,
            saldo = 37_600,
            totalKg = 8.7,
            noHp = "081234560107",
        ),
        User(
            id = "u-010",
            nama = "Dewi Kartika",
            username = "dewi",
            email = "dewi@sampahkita.id",
            role = Role.NASABAH,
            saldo = 17_500,
            totalKg = 9.6,
            noHp = "081234560108",
        ),
        User(
            id = "u-011",
            nama = "Agus Pratama",
            username = "agus",
            email = "agus@sampahkita.id",
            role = Role.NASABAH,
            saldo = 34_900,
            totalKg = 9.9,
            noHp = "081234560109",
        ),
    )

    val akun: List<AkunDemo> = listOf(
        AkunDemo(nasabah, "123456"),
        AkunDemo(petugas, "123456"),
    ) + wargaTambahan.map { AkunDemo(it, "123456") }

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
        KategoriSampah("k-06", "Minyak Jelantah", 5_000, "minyak"),
    )

    /** Faktor pengali harga per Bank Sampah (harga dasar = [kategori]). */
    val faktorHargaBank: Map<String, Double> = mapOf(
        "bs-01" to 1.00,
        "bs-02" to 1.05,
        "bs-03" to 0.95,
        "bs-04" to 1.10,
    )

    /** Harga per kg di satu Bank Sampah: harga dasar × faktor bank, dibulatkan ke kelipatan Rp50. */
    fun hargaDiBank(hargaDasar: Long, bankSampahId: String?): Long {
        val faktor = bankSampahId?.let { faktorHargaBank[it] } ?: 1.0
        return (hargaDasar * faktor / 50).roundToLong() * 50
    }

    /** Riwayat transaksi nasabah demo, urut dari yang terbaru. */
    /**
     * Riwayat transaksi nasabah demo, urut dari yang terbaru.
     * Nominal setor = berat × harga dasar [kategori]; total setor − pencairan = saldo 45.500.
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
            "t-005", JenisTransaksi.SETOR, 7_500, "Setor Minyak Jelantah 1,5 kg", "2026-10-27 15:20",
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

    /**
     * Transaksi warga contoh tambahan di Bank Sampah Candisari (bs-01) untuk demo laporan bulanan.
     * Nominal setor = berat × harga dasar [kategori]; total setor − pencairan konsisten dengan saldo tiap warga.
     */
    val transaksiWargaLain: List<Transaksi> = listOf(
        setorWarga("t-101", "u-003", "Anggun Zuhairotul Aulia", 15_500, "Setor Botol PET 2,0 kg & Kardus 3,0 kg", "2026-11-08 09:20", listOf(berat("k-02", 2.0), berat("k-01", 3.0))),
        setorWarga("t-102", "u-003", "Anggun Zuhairotul Aulia", 17_000, "Setor Kaleng Aluminium 1,0 kg & Kertas HVS 2,5 kg", "2026-12-06 09:30", listOf(berat("k-05", 1.0), berat("k-04", 2.5))),
        setorWarga("t-103", "u-003", "Anggun Zuhairotul Aulia", 10_000, "Setor Minyak Jelantah 2,0 kg", "2026-12-13 10:15", listOf(berat("k-06", 2.0))),
        cairWarga("t-104", "u-003", "Anggun Zuhairotul Aulia", 15_000, "2026-12-13 10:30"),

        setorWarga("t-105", "u-004", "Choirunisa Tri Indriati", 17_000, "Setor Gelas Plastik 2,0 kg & Botol PET 2,5 kg", "2026-11-15 09:45", listOf(berat("k-03", 2.0), berat("k-02", 2.5))),
        setorWarga("t-106", "u-004", "Choirunisa Tri Indriati", 15_600, "Setor Kardus 4,0 kg & Gelas Plastik 1,6 kg", "2026-12-06 10:05", listOf(berat("k-01", 4.0), berat("k-03", 1.6))),
        setorWarga("t-107", "u-004", "Choirunisa Tri Indriati", 12_000, "Setor Botol PET 3,0 kg", "2026-12-13 09:50", listOf(berat("k-02", 3.0))),

        setorWarga("t-108", "u-005", "Andrian Wischanggih Moely Saputra", 23_000, "Setor Kaleng Aluminium 1,5 kg & Kardus 2,0 kg", "2026-11-08 10:10", listOf(berat("k-05", 1.5), berat("k-01", 2.0))),
        setorWarga("t-109", "u-005", "Andrian Wischanggih Moely Saputra", 20_000, "Setor Minyak Jelantah 2,4 kg & Botol PET 2,0 kg", "2026-12-06 09:40", listOf(berat("k-06", 2.4), berat("k-02", 2.0))),
        cairWarga("t-110", "u-005", "Andrian Wischanggih Moely Saputra", 20_000, "2026-12-13 10:05"),

        setorWarga("t-111", "u-006", "Favian Nazmi", 20_000, "Setor Kertas HVS 4,0 kg & Botol PET 3,0 kg", "2026-11-15 10:20", listOf(berat("k-04", 4.0), berat("k-02", 3.0))),
        setorWarga("t-112", "u-006", "Favian Nazmi", 26_000, "Setor Kaleng Aluminium 1,5 kg & Kardus 3,2 kg", "2026-12-06 10:25", listOf(berat("k-05", 1.5), berat("k-01", 3.2))),
        setorWarga("t-113", "u-006", "Favian Nazmi", 7_000, "Setor Gelas Plastik 2,0 kg", "2026-12-13 10:40", listOf(berat("k-03", 2.0))),

        setorWarga("t-114", "u-007", "M. Dwijoyo Gustriando", 21_000, "Setor Minyak Jelantah 3,0 kg & Kardus 2,4 kg", "2026-11-22 09:30", listOf(berat("k-06", 3.0), berat("k-01", 2.4))),
        setorWarga("t-115", "u-007", "M. Dwijoyo Gustriando", 16_000, "Setor Botol PET 2,5 kg & Kertas HVS 3,0 kg", "2026-12-06 10:45", listOf(berat("k-02", 2.5), berat("k-04", 3.0))),
        cairWarga("t-116", "u-007", "M. Dwijoyo Gustriando", 10_000, "2026-12-13 10:50"),

        setorWarga("t-117", "u-008", "Siti Aminah", 16_000, "Setor Kardus 3,6 kg & Gelas Plastik 2,0 kg", "2026-11-22 10:00", listOf(berat("k-01", 3.6), berat("k-03", 2.0))),
        setorWarga("t-118", "u-008", "Siti Aminah", 15_000, "Setor Minyak Jelantah 1,8 kg & Botol PET 1,5 kg", "2026-12-06 09:15", listOf(berat("k-06", 1.8), berat("k-02", 1.5))),

        setorWarga("t-119", "u-009", "Hendra Wijaya", 14_600, "Setor Kaleng Aluminium 0,8 kg & Kertas HVS 2,5 kg", "2026-11-29 09:10", listOf(berat("k-05", 0.8), berat("k-04", 2.5))),
        setorWarga("t-120", "u-009", "Hendra Wijaya", 23_000, "Setor Kardus 4,4 kg & Kaleng Aluminium 1,0 kg", "2026-12-13 09:20", listOf(berat("k-01", 4.4), berat("k-05", 1.0))),

        setorWarga("t-121", "u-010", "Dewi Kartika", 17_500, "Setor Botol PET 3,5 kg & Gelas Plastik 1,0 kg", "2026-11-29 09:50", listOf(berat("k-02", 3.5), berat("k-03", 1.0))),
        setorWarga("t-122", "u-010", "Dewi Kartika", 15_000, "Setor Kertas HVS 3,5 kg & Minyak Jelantah 1,6 kg", "2026-12-13 09:35", listOf(berat("k-04", 3.5), berat("k-06", 1.6))),
        cairWarga("t-123", "u-010", "Dewi Kartika", 15_000, "2026-12-13 10:55"),

        setorWarga("t-124", "u-011", "Agus Pratama", 12_500, "Setor Kardus 5,0 kg", "2026-11-29 10:25", listOf(berat("k-01", 5.0))),
        setorWarga("t-125", "u-011", "Agus Pratama", 16_400, "Setor Gelas Plastik 2,4 kg & Botol PET 2,0 kg", "2026-12-06 10:10", listOf(berat("k-03", 2.4), berat("k-02", 2.0))),
        setorWarga("t-126", "u-011", "Agus Pratama", 6_000, "Setor Kaleng Aluminium 0,5 kg", "2026-12-13 10:15", listOf(berat("k-05", 0.5))),
    )

    private fun setorWarga(
        id: String,
        nasabahId: String,
        nasabahNama: String,
        nominal: Long,
        keterangan: String,
        tanggal: String,
        rincian: List<ItemSetor>,
    ) = Transaksi(
        id = id,
        jenis = JenisTransaksi.SETOR,
        nominal = nominal,
        keterangan = keterangan,
        tanggal = tanggal,
        status = StatusTransaksi.BERHASIL,
        rincian = rincian,
        petugas = petugas.nama,
        bankSampahId = "bs-01",
        nasabahId = nasabahId,
        nasabahNama = nasabahNama,
    )

    private fun cairWarga(
        id: String,
        nasabahId: String,
        nasabahNama: String,
        nominal: Long,
        tanggal: String,
    ) = Transaksi(
        id = id,
        jenis = JenisTransaksi.PENCAIRAN,
        nominal = nominal,
        keterangan = "Pencairan tunai di Bank Sampah Candisari",
        tanggal = tanggal,
        status = StatusTransaksi.BERHASIL,
        petugas = petugas.nama,
        bankSampahId = "bs-01",
        nasabahId = nasabahId,
        nasabahNama = nasabahNama,
    )

    /** Item hasil timbangan (perkiraan = aktual). */
    private fun berat(kategoriId: String, kg: Double) = ItemSetor(kategoriId, kg, kg)

    private fun jam(buka: String, tutup: String) = JamBukaTutup(LocalTime.parse(buka), LocalTime.parse(tutup))

    private fun seninSampaiSabtu(buka: String, tutup: String): Map<HariOperasional, JamBukaTutup> =
        (HariOperasional.entries - HariOperasional.MINGGU).associateWith { jam(buka, tutup) }
}
