package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Transaksi (setoran + pencairan) di memori, diawali data dari [DummyData].
 * Saldo diubah lewat [users] supaya meniru transaksi Firestore.
 */
class FakeTransaksiRepository(
    private val users: FakeUserRepository = FakeUserRepository(),
    private val sekarang: () -> LocalDateTime = { LocalDateTime.now() },
) : TransaksiRepository, PencairanRepository {

    private val semua = MutableStateFlow(
        DummyData.transaksi.map { it.copy(nasabahId = DummyData.nasabah.id, nasabahNama = DummyData.nasabah.nama) },
    )
    private var nomorUrut = DummyData.transaksi.size

    // ---------- TransaksiRepository ----------

    override fun riwayat(userId: String, batas: Int): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.nasabahId == userId }.sortedByDescending { it.tanggal }.take(batas)
    }

    override fun setoranUnit(bankSampahId: String, tanggal: LocalDate): Flow<List<Transaksi>> = semua.map { list ->
        list.filter {
            it.jenis == JenisTransaksi.SETOR && it.bankSampahId == bankSampahId &&
                it.tanggal.startsWith(tanggal.toString())
        }
    }

    // ---------- PencairanRepository ----------

    override fun pengajuanSaya(nasabahId: String): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.jenis == JenisTransaksi.PENCAIRAN && it.nasabahId == nasabahId }
            .sortedByDescending { it.tanggal }
    }

    override suspend fun ajukan(nasabah: User, nominal: Long, bank: BankSampah) {
        tambah(
            Transaksi(
                id = idBaru(),
                jenis = JenisTransaksi.PENCAIRAN,
                nominal = nominal,
                keterangan = "Pencairan tunai di ${bank.nama}",
                tanggal = waktuSekarang(),
                status = StatusTransaksi.MENUNGGU_VALIDASI,
                bankSampahId = bank.id,
                nasabahId = nasabah.id,
                nasabahNama = nasabah.nama,
            ),
        )
    }

    override fun daftarMenunggu(): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.jenis == JenisTransaksi.PENCAIRAN && it.status == StatusTransaksi.MENUNGGU_VALIDASI }
            .sortedBy { it.tanggal }
    }

    override suspend fun setujui(transaksiId: String, petugas: User) {
        val t = pengajuanMenunggu(transaksiId)
        val saldo = users.getUser(t.nasabahId)?.saldo ?: 0
        if (saldo < t.nominal) throw OperasiGagalException("Saldo nasabah tidak mencukupi")
        ganti(t.copy(status = StatusTransaksi.BERHASIL, petugas = petugas.nama))
        users.ubahSaldo(t.nasabahId, -t.nominal)
    }

    override suspend fun tolak(transaksiId: String, petugas: User, alasan: String) {
        val t = pengajuanMenunggu(transaksiId)
        ganti(t.copy(status = StatusTransaksi.DITOLAK, petugas = petugas.nama, alasanDitolak = alasan))
    }

    // ---------- Dipakai FakeTiketRepository ----------

    /** Catat setoran yang sudah ditimbang petugas (status BERHASIL). */
    fun catatSetoran(
        nasabah: User,
        nominal: Long,
        rincian: List<ItemSetor>,
        bankSampahId: String,
        petugas: String,
        keterangan: String,
    ): Transaksi = tambah(
        Transaksi(
            id = idBaru(),
            jenis = JenisTransaksi.SETOR,
            nominal = nominal,
            keterangan = keterangan,
            tanggal = waktuSekarang(),
            status = StatusTransaksi.BERHASIL,
            rincian = rincian,
            petugas = petugas,
            bankSampahId = bankSampahId,
            nasabahId = nasabah.id,
            nasabahNama = nasabah.nama,
        ),
    )

    private fun pengajuanMenunggu(id: String): Transaksi {
        val t = semua.value.firstOrNull { it.id == id } ?: throw OperasiGagalException("Pengajuan tidak ditemukan")
        if (t.jenis != JenisTransaksi.PENCAIRAN || t.status != StatusTransaksi.MENUNGGU_VALIDASI) {
            throw OperasiGagalException("Pengajuan sudah diproses petugas lain")
        }
        return t
    }

    private fun ganti(transaksi: Transaksi) {
        semua.update { list -> list.map { if (it.id == transaksi.id) transaksi else it } }
    }

    private fun tambah(transaksi: Transaksi): Transaksi {
        semua.update { it + transaksi }
        return transaksi
    }

    private fun idBaru(): String {
        nomorUrut += 1
        return "t-" + nomorUrut.toString().padStart(3, '0')
    }

    private fun waktuSekarang(): String = sekarang().format(FORMAT_WAKTU)

    private companion object {
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
