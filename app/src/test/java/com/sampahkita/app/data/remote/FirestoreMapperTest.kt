package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeKategoriRepository
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JamBukaTutup
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.remote.dto.BankSampahDto
import com.sampahkita.app.data.remote.dto.ItemTiketDto
import com.sampahkita.app.data.remote.dto.KategoriDto
import com.sampahkita.app.data.remote.dto.StatusTransaksiFirestore
import com.sampahkita.app.data.remote.dto.TiketDto
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.remote.dto.UserDto
import com.sampahkita.app.data.repository.totalSatuan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FirestoreMapperTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    @Test
    fun timestampDiformatSesuaiModelDomain() {
        // 2026-12-01 03:30 UTC = 10:30 WIB
        val ts = Timestamp(Instant.parse("2026-12-01T03:30:00Z").epochSecond, 0)
        assertEquals("2026-12-01 10:30", ts.keTeksWaktu(jakarta))
    }

    @Test
    fun statusTransaksiBolakBalik() {
        for (jenis in JenisTransaksi.entries) {
            for (status in StatusTransaksi.entries) {
                assertEquals(status, status.toFirestore(jenis).toDomain())
            }
        }
        assertEquals(StatusTransaksiFirestore.SELESAI, StatusTransaksi.BERHASIL.toFirestore(JenisTransaksi.SETOR))
        assertEquals(StatusTransaksiFirestore.DISETUJUI, StatusTransaksi.BERHASIL.toFirestore(JenisTransaksi.PENCAIRAN))
    }

    @Test
    fun transaksiDtoKeDomain() {
        val t = TransaksiDto(
            id = "tr-1", userId = "u-1", userNama = "Rina", jenis = "PENCAIRAN", nominal = 25_000,
            status = "DITOLAK", alasanTolak = "Saldo kurang", bankSampahId = "bs-01", petugasNama = "Budi",
        ).toDomain()
        assertEquals(JenisTransaksi.PENCAIRAN, t.jenis)
        assertEquals(StatusTransaksi.DITOLAK, t.status)
        assertEquals("u-1", t.nasabahId)
        assertEquals("Rina", t.nasabahNama)
        assertEquals("Saldo kurang", t.alasanDitolak)
        assertEquals("Budi", t.petugas)
    }

    @Test
    fun rincianSetoranDiambilDariItemsTransaksi() {
        val t = TransaksiDto(
            jenis = "SETOR",
            status = "SELESAI",
            items = listOf(ItemTiketDto(kategoriId = "k-01", nama = "Kardus", perkiraanKg = 1.0, beratAktualKg = 1.4)),
        ).toDomain()
        assertEquals(StatusTransaksi.BERHASIL, t.status)
        assertEquals(1.4, t.rincian.single().beratAktualKg!!, 0.0)
    }

    // ---------- Satuan (kg / liter) ----------

    /** Data sebelum ada field satuan: minyak dalam kg, 1 kg kira-kira 1,1 L. */
    @Test
    fun itemMinyakLamaTanpaSatuanDikonversiKeLiter() {
        val item = ItemTiketDto(kategoriId = "k-06", perkiraanKg = 1.5, beratAktualKg = 2.0).toDomain()
        assertEquals(SatuanSampah.LITER, item.satuan)
        assertEquals(1.65, item.perkiraanKg, 1e-9)
        assertEquals(2.2, item.beratAktualKg!!, 1e-9)
        assertNull(ItemTiketDto(kategoriId = "k-06", perkiraanKg = 1.5).toDomain().beratAktualKg)
    }

    @Test
    fun itemMinyakBaruTidakDikonversiLagi() {
        val item = ItemTiketDto(kategoriId = "k-06", perkiraanKg = 1.5, beratAktualKg = 1.5, satuan = "LITER").toDomain()
        assertEquals(SatuanSampah.LITER, item.satuan)
        assertEquals(1.5, item.perkiraanKg, 0.0)
        assertEquals(1.5, item.beratAktualKg!!, 0.0)
    }

    @Test
    fun kategoriLainTanpaSatuanTetapKg() {
        for (id in listOf("k-01", "k-02", "k-03", "k-04", "k-05")) {
            val item = ItemTiketDto(kategoriId = id, perkiraanKg = 1.5, beratAktualKg = 1.4).toDomain()
            assertEquals(SatuanSampah.KG, item.satuan)
            assertEquals(1.5, item.perkiraanKg, 0.0)
            assertEquals(1.4, item.beratAktualKg!!, 0.0)
        }
    }

    @Test
    fun subtotalLamaTidakBerubahWalauJumlahDikonversi() {
        val t = TransaksiDto(
            jenis = "SETOR", status = "SELESAI", nominal = 7_500,
            items = listOf(
                ItemTiketDto("k-06", "Minyak Jelantah", 1.5, beratAktualKg = 1.5, hargaPerKg = 5_000, subtotal = 7_500),
            ),
        ).toDomain()
        assertEquals(7_500L, t.rincian.single().subtotal)
        assertEquals(7_500L, t.nominal)
    }

    @Test
    fun kategoriTanpaSatuanMemakaiBawaan() {
        assertEquals(SatuanSampah.LITER, KategoriDto(id = "k-06").toDomain(5_000).satuan)
        assertEquals(SatuanSampah.KG, KategoriDto(id = "k-01").toDomain(2_500).satuan)
        // Field di Firestore menang atas bawaan; salah ketik jatuh ke bawaan.
        assertEquals(SatuanSampah.LITER, KategoriDto(id = "k-07", satuan = "LITER").toDomain(0).satuan)
        assertEquals(SatuanSampah.LITER, KategoriDto(id = "k-06", satuan = "ltr").toDomain(0).satuan)
    }

    @Test
    fun itemTiketBaruSelaluMenulisSatuan() {
        assertEquals("LITER", ItemSetor("k-06", 1.5).toDto("Minyak Jelantah").satuan)
        assertEquals("KG", ItemSetor("k-01", 1.5).toDto("Kardus").satuan)
        assertEquals(1.5, ItemSetor("k-06", 1.5).toDto("Minyak Jelantah").toDomain().perkiraanKg, 0.0)
    }

    @Test
    fun keteranganSetorLamaDisusunUlangDalamLiter() {
        val t = TransaksiDto(
            jenis = "SETOR", status = "SELESAI", keterangan = "Setor Minyak Jelantah 2,0 kg & Kardus 1,4 kg",
            items = listOf(
                ItemTiketDto("k-06", "Minyak Jelantah", 1.0, beratAktualKg = 2.0),
                ItemTiketDto("k-01", "Kardus", 1.0, beratAktualKg = 1.4),
            ),
        )
        assertEquals("Setor Minyak Jelantah 2,2 L & Kardus 1,4 kg", t.toDomain().keterangan)
        // Tanpa items (atau pencairan) keterangan tersimpan dipakai apa adanya.
        assertEquals(t.keterangan, t.copy(items = emptyList()).toDomain().keterangan)
        assertEquals("Pencairan tunai", TransaksiDto(jenis = "PENCAIRAN", keterangan = "Pencairan tunai").toDomain().keterangan)
    }

    /** Inti konfirmasiSetoran di FirestoreTiketRepository (yang ditulis ke tiket & transaksi). */
    @Test
    fun setoranCampuranDipisahPerSatuanDanMenulisSatuan() {
        val items = listOf(
            ItemTiketDto("k-01", "Kardus", 1.0, satuan = "KG").ditimbang(2.0, harga = 2_500),
            ItemTiketDto("k-02", "Botol PET", 1.0, satuan = "KG").ditimbang(1.5, harga = 4_000),
            ItemTiketDto("k-06", "Minyak Jelantah", 1.0, satuan = "LITER").ditimbang(2.5, harga = 5_000),
        )
        assertEquals(listOf("KG", "KG", "LITER"), items.map { it.satuan })
        assertEquals(listOf(5_000L, 6_000L, 12_500L), items.map { it.subtotal })
        val domain = items.map { it.toDomain() }
        assertEquals(3.5, totalSatuan(domain, SatuanSampah.KG), 0.0)
        assertEquals(2.5, totalSatuan(domain, SatuanSampah.LITER), 0.0)
    }

    /** Tiket yang dibuat aplikasi versi lama lalu dikonfirmasi petugas versi baru. */
    @Test
    fun tiketLamaDikonfirmasiMemakaiPerkiraanDalamLiter() {
        val lama = ItemTiketDto("k-06", "Minyak Jelantah", perkiraanKg = 1.5)
        val tanpaTimbangan = lama.ditimbang(null, harga = 5_000)
        assertEquals(1.65, tanpaTimbangan.beratAktualKg!!, 1e-9)
        assertEquals(8_250L, tanpaTimbangan.subtotal)
        // Angka dari petugas sudah liter: tidak dikonversi saat ditulis maupun saat dibaca lagi.
        val ditimbang = lama.ditimbang(2.0, harga = 5_000)
        assertEquals("LITER", ditimbang.satuan)
        assertEquals(10_000L, ditimbang.subtotal)
        assertEquals(2.0, ditimbang.toDomain().beratAktualKg!!, 0.0)
        assertEquals(1.65, ditimbang.toDomain().perkiraanKg, 1e-9)
    }

    @Test
    fun totalLiterUserBolakBalik() {
        val user = UserDto(id = "u-1", totalKg = 11.5, totalLiter = 2.0).toDomain()
        assertEquals(11.5, user.totalKg, 0.0)
        assertEquals(2.0, user.totalLiter, 0.0)
        assertEquals(2.0, user.toDto().totalLiter, 0.0)
        // Dokumen user lama belum punya totalLiter.
        assertEquals(0.0, UserDto(totalKg = 3.0).toDomain().totalLiter, 0.0)
    }

    @Test
    fun nilaiTidakDikenalJatuhKeBawaanAman() {
        assertEquals(Role.NASABAH, UserDto(role = "ADMIN").toDomain().role)
        assertEquals(StatusTransaksi.MENUNGGU_VALIDASI, TransaksiDto(status = "???").toDomain().status)
    }

    @Test
    fun tiketMenungguYangLewatExpiresAtJadiKedaluwarsa() {
        val sekarang = Instant.parse("2026-12-02T12:00:00Z")
        val lewat = Timestamp(sekarang.minusSeconds(60).epochSecond, 0)
        val belum = Timestamp(sekarang.plusSeconds(60).epochSecond, 0)

        assertEquals(StatusTiket.KEDALUWARSA, TiketDto(status = "MENUNGGU", expiresAt = lewat).toDomain(sekarang).status)
        assertEquals(StatusTiket.MENUNGGU, TiketDto(status = "MENUNGGU", expiresAt = belum).toDomain(sekarang).status)
        // Tiket yang sudah selesai tetap SELESAI walau waktunya lewat.
        assertEquals(StatusTiket.SELESAI, TiketDto(status = "SELESAI", expiresAt = lewat).toDomain(sekarang).status)
    }

    @Test
    fun bankSampahBolakBalikFirestore() {
        DummyData.bankSampah.forEach { bank ->
            val dto = bank.toDto()
            assertTrue(dto.jamOperasional.values.flatten().all { Regex("""\d{2}:\d{2}""").matches(it) })
            assertEquals(bank, dto.copy(id = bank.id).toDomain())
        }
        val candisari = SeedData.bankSampah.first { it.id == "bs-01" }
        assertEquals(mapOf("MINGGU" to listOf("09:00", "11:00")), candisari.jamOperasional)
        assertNull(SeedData.bankSampah.first { it.id == "bs-04" }.kontak)
    }

    @Test
    fun jamOperasionalSalahKetikDianggapTutup() {
        val jadwal = bacaJamOperasional(
            mapOf(
                "senin" to listOf("8:00", "15:00"), // huruf kecil & jam satu digit tetap terbaca
                "LIBUR" to listOf("08:00", "09:00"), // bukan nama hari
                "SELASA" to listOf("15:00", "08:00"), // tutup sebelum buka
                "RABU" to listOf("08:00"), // jam tutup hilang
                "KAMIS" to listOf("08.00", "15.00"), // pemisah titik
            ),
        )
        assertEquals(mapOf(HariOperasional.SENIN to JamBukaTutup(LocalTime.of(8, 0), LocalTime.of(15, 0))), jadwal)
        // Kontak kosong disembunyikan, tanggal tutup rusak diabaikan.
        val bank = BankSampahDto(kontak = " ", tutupHariIni = true, tutupTanggal = "kemarin").toDomain()
        assertNull(bank.kontak)
        assertNull(bank.tutupTanggal)
        assertEquals(LocalDate.of(2026, 12, 14), BankSampahDto(tutupTanggal = "2026-12-14").toDomain().tutupTanggal)
    }

    /** Data Bank Sampah di aplikasi harus sama dengan sumber script tools/seed-petugas. */
    @Test
    fun dataBankSamaDenganBankSampahJson() {
        val file = listOf(File("../tools/seed-petugas/bank-sampah.json"), File("tools/seed-petugas/bank-sampah.json"))
            .first { it.exists() }
        val json = JSONArray(file.readText())
        assertEquals(DummyData.bankSampah.size, json.length())
        for (i in 0 until json.length()) {
            val o = json.getJSONObject(i)
            val bank = DummyData.bankSampah.first { it.id == o.getString("id") }
            assertEquals(o.getString("nama"), bank.nama)
            assertEquals(o.getString("alamat"), bank.alamat)
            assertEquals(o.getDouble("lat"), bank.lat, 0.0)
            assertEquals(o.getDouble("lng"), bank.lng, 0.0)
            assertEquals(if (o.isNull("kontak")) null else o.getString("kontak"), bank.kontak)
            assertEquals(o.getBoolean("jamPerkiraan"), bank.jamPerkiraan)
            val jam = o.getJSONObject("jamOperasional")
            val dariJson = jam.keys().asSequence().associateWith { hari ->
                jam.getJSONArray(hari).let { a -> List(a.length()) { a.getString(it) } }
            }
            assertEquals("jamOperasional ${bank.id}", dariJson, bank.jamOperasional.keFirestore())
        }
    }

    @Test
    fun seedSamaDenganModeDataPalsu() = runBlocking {
        assertEquals(6, SeedData.kategori.size)
        assertEquals(4, SeedData.bankSampah.size)
        assertEquals((1..6).toList(), SeedData.kategori.map { it.urutan })
        assertEquals(listOf("KG", "KG", "KG", "KG", "KG", "LITER"), SeedData.kategori.map { it.satuan })
        val fake = FakeKategoriRepository()
        SeedData.bankSampah.forEach { bank ->
            assertTrue("lat/lng terisi: ${bank.id}", bank.lat != 0.0 && bank.lng != 0.0)
            val hargaFake = fake.kategori(bank.id).first().associate { it.id to it.hargaPerKg }
            val hargaSeed = SeedData.harga(bank.id, updatedBy = "uid").associate { it.id to it.hargaPerKg }
            assertEquals("harga ${bank.id}", hargaFake, hargaSeed)
        }
    }
}
