package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeKategoriRepository
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.isBukaPada
import com.sampahkita.app.data.remote.dto.ItemTiketDto
import com.sampahkita.app.data.remote.dto.StatusTransaksiFirestore
import com.sampahkita.app.data.remote.dto.TiketDto
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.remote.dto.UserDto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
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
    fun jamBankSampahBolakBalikDanTetapTerbacaIsBukaPada() {
        DummyData.bankSampah.forEach { bank ->
            val (buka, tutup) = SeedData.pisahJam(bank.jamBuka)
            assertTrue("format HH:mm: $buka", Regex("""\d{2}:\d{2}""").matches(buka))
            assertEquals(bank.jamBuka, gabungJam(buka, tutup))
        }
        val dto = SeedData.bankSampah.first { it.id == "bs-01" } // 08:00–15:00
        assertEquals("08:00", dto.jamBuka)
        assertTrue(dto.toDomain().isBukaPada(LocalTime.of(9, 0)))
    }

    @Test
    fun seedSamaDenganModeDataPalsu() = runBlocking {
        assertEquals(6, SeedData.kategori.size)
        assertEquals(4, SeedData.bankSampah.size)
        assertEquals((1..6).toList(), SeedData.kategori.map { it.urutan })
        val fake = FakeKategoriRepository()
        SeedData.bankSampah.forEach { bank ->
            assertTrue("lat/lng terisi: ${bank.id}", bank.lat != 0.0 && bank.lng != 0.0)
            val hargaFake = fake.kategori(bank.id).first().associate { it.id to it.hargaPerKg }
            val hargaSeed = SeedData.harga(bank.id, updatedBy = "uid").associate { it.id to it.hargaPerKg }
            assertEquals("harga ${bank.id}", hargaFake, hargaSeed)
        }
    }
}
