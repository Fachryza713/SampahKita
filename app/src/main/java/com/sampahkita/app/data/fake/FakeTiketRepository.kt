package com.sampahkita.app.data.fake

import com.sampahkita.app.data.model.HasilSetoran
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.buatKodeTiket
import com.sampahkita.app.data.repository.keteranganSetor
import com.sampahkita.app.data.repository.subtotal
import com.sampahkita.app.data.repository.totalSatuan
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Menyimpan tiket di memori (hilang saat aplikasi ditutup). */
class FakeTiketRepository(
    private val users: FakeUserRepository = FakeUserRepository(),
    private val transaksi: FakeTransaksiRepository = FakeTransaksiRepository(users),
    private val kategoriRepository: KategoriRepository = FakeKategoriRepository(),
    private val sekarang: () -> LocalDateTime = { LocalDateTime.now() },
) : TiketRepository {

    private val semuaTiket = MutableStateFlow<List<TiketSetor>>(emptyList())

    /** Meniru runTransaction: konfirmasi tiket yang sama tidak boleh berjalan bersamaan. */
    private val kunci = Mutex()

    override fun tiketSaya(nasabahId: String): Flow<List<TiketSetor>> = semuaTiket.map { list ->
        list.filter { it.nasabahId == nasabahId }.map { it.denganKedaluwarsa() }.asReversed()
    }

    override suspend fun buatTiket(
        nasabah: User,
        bankSampahId: String,
        items: List<ItemSetor>,
        kategori: List<KategoriSampah>,
    ): TiketSetor {
        val waktu = sekarang()
        val tiket = TiketSetor(
            id = "tk-${semuaTiket.value.size + 1}",
            kodeQr = buatKodeTiket(waktu.toLocalDate()),
            bankSampahId = bankSampahId,
            items = items,
            status = StatusTiket.MENUNGGU,
            dibuat = waktu.format(FORMAT_WAKTU),
            nasabahId = nasabah.id,
            nasabahNama = nasabah.nama,
        )
        semuaTiket.update { it + tiket }
        return tiket
    }

    override suspend fun batalkan(tiketId: String) = ubah(tiketId) { it.copy(status = StatusTiket.BATAL) }

    override suspend fun cariByKode(kode: String): TiketSetor? =
        semuaTiket.value.lastOrNull { it.kodeQr.equals(kode.trim(), ignoreCase = true) }?.denganKedaluwarsa()

    override suspend fun cariById(tiketId: String): TiketSetor? =
        semuaTiket.value.firstOrNull { it.id == tiketId }?.denganKedaluwarsa()

    override suspend fun konfirmasiSetoran(
        tiketId: String,
        beratAktual: Map<String, Double>,
        petugas: User,
    ): HasilSetoran = kunci.withLock {
        val tiket = semuaTiket.value.firstOrNull { it.id == tiketId }?.denganKedaluwarsa()
            ?: throw OperasiGagalException("Tiket tidak ditemukan")
        when (tiket.status) {
            StatusTiket.MENUNGGU -> Unit
            StatusTiket.SELESAI -> throw OperasiGagalException("Tiket sudah dipakai")
            StatusTiket.BATAL -> throw OperasiGagalException("Tiket sudah dibatalkan")
            StatusTiket.KEDALUWARSA -> throw OperasiGagalException("Tiket kedaluwarsa")
        }
        val nasabah = users.getUser(tiket.nasabahId) ?: throw OperasiGagalException("Data nasabah tidak ditemukan")
        val harga = kategoriRepository.kategori(tiket.bankSampahId).first()
        val rincian = tiket.items.map { item ->
            val jumlah = beratAktual[item.kategoriId] ?: item.perkiraanKg
            val hargaItem = harga.firstOrNull { it.id == item.kategoriId }?.hargaPerKg ?: 0
            item.copy(beratAktualKg = jumlah, subtotal = subtotal(jumlah, hargaItem))
        }
        val total = rincian.sumOf { it.subtotal ?: 0 }
        val totalKg = totalSatuan(rincian, SatuanSampah.KG)
        val totalLiter = totalSatuan(rincian, SatuanSampah.LITER)

        ubah(tiketId) { it.copy(status = StatusTiket.SELESAI, items = rincian, total = total) }
        users.ubahSaldo(nasabah.id, total, totalKg, totalLiter)
        transaksi.catatSetoran(
            nasabah = nasabah,
            nominal = total,
            rincian = rincian,
            bankSampahId = tiket.bankSampahId,
            petugas = petugas.nama,
            keterangan = keteranganSetor(
                rincian.map { item -> (harga.firstOrNull { it.id == item.kategoriId }?.nama ?: item.kategoriId) to item },
            ),
            tiketId = tiketId,
        )
        HasilSetoran(
            kode = tiket.kodeQr,
            namaNasabah = nasabah.nama,
            totalKg = totalKg,
            total = total,
            totalLiter = totalLiter,
        )
    }

    /** Tiket MENUNGGU yang sudah lewat 24 jam ditampilkan sebagai KEDALUWARSA. */
    private fun TiketSetor.denganKedaluwarsa(): TiketSetor {
        val lewat = runCatching { sekarang().isAfter(LocalDateTime.parse(berlakuSampai, FORMAT_WAKTU)) }.getOrDefault(false)
        return if (status == StatusTiket.MENUNGGU && lewat) copy(status = StatusTiket.KEDALUWARSA) else this
    }

    // Ubah satu tiket berdasarkan id; tiket lain tetap.
    private fun ubah(tiketId: String, ubah: (TiketSetor) -> TiketSetor) {
        semuaTiket.update { list -> list.map { if (it.id == tiketId) ubah(it) else it } }
    }

    // Format waktu yang dipakai semua data: "2026-11-18 10:15".
    private companion object {
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
