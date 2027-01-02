package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.data.repository.isiNotifPengajuan
import com.sampahkita.app.ui.common.formatRupiah
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Transaksi (setoran + pencairan) di memori, diawali data dari [DummyData].
 * Saldo diubah lewat [users] dan notifikasi lewat [notifikasi], meniru transaksi Firestore.
 */
class FakeTransaksiRepository(
    private val users: FakeUserRepository = FakeUserRepository(),
    private val sekarang: () -> LocalDateTime = { LocalDateTime.now() },
    private val notifikasi: FakeNotifikasiRepository = FakeNotifikasiRepository(sekarang),
) : TransaksiRepository, PencairanRepository {

    private val semua = MutableStateFlow(
        DummyData.transaksi.map { it.copy(nasabahId = DummyData.nasabah.id, nasabahNama = DummyData.nasabah.nama) },
    )
    private var nomorUrut = DummyData.transaksi.size

    // ---------- TransaksiRepository ----------

    override fun riwayat(userId: String, batas: Int): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.nasabahId == userId }.sortedByDescending { it.tanggal }.take(batas)
    }

    override fun setoranNasabah(userId: String, mulai: LocalDate, selesai: LocalDate): Flow<List<Transaksi>> =
        semua.map { list ->
            list.filter { it.nasabahId == userId && it.setoranPada(mulai, selesai) }.sortedByDescending { it.tanggal }
        }

    override fun setoranUnit(bankSampahId: String, mulai: LocalDate, selesai: LocalDate): Flow<List<Transaksi>> =
        semua.map { list ->
            list.filter { it.bankSampahId == bankSampahId && it.setoranPada(mulai, selesai) }.sortedBy { it.tanggal }
        }

    // Benar jika transaksi ini setoran dan tanggalnya di dalam rentang.
    private fun Transaksi.setoranPada(mulai: LocalDate, selesai: LocalDate): Boolean =
        jenis == JenisTransaksi.SETOR && LocalDate.parse(tanggal.take(10)) in mulai..selesai

    override suspend fun cariTransaksi(userId: String, transaksiId: String?, tiketId: String?): Transaksi? =
        semua.value.firstOrNull { t ->
            t.nasabahId == userId &&
                ((transaksiId != null && t.id == transaksiId) || (tiketId != null && t.tiketId == tiketId))
        }

    // ---------- PencairanRepository ----------

    override fun pengajuanSaya(nasabahId: String, batas: Int): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.jenis == JenisTransaksi.PENCAIRAN && it.nasabahId == nasabahId }
            .sortedByDescending { it.tanggal }
            .take(batas)
    }

    override fun pengajuanMenunggu(nasabahId: String): Flow<List<Transaksi>> = semua.map { list ->
        list.filter {
            it.jenis == JenisTransaksi.PENCAIRAN && it.nasabahId == nasabahId &&
                it.status == StatusTransaksi.MENUNGGU_VALIDASI
        }
    }

    override suspend fun ajukan(nasabah: User, nominal: Long, bank: BankSampah) {
        val t = tambah(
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
        // Pengganti bankSampah.petugasIds: petugas demo yang bertugas di unit itu.
        DummyData.akun.map { it.user }
            .filter { it.role == Role.PETUGAS && it.bankSampahId == bank.id }
            .forEach { petugas ->
                notifikasi.tambah(
                    uid = petugas.id,
                    judul = "Pengajuan pencairan baru",
                    isi = isiNotifPengajuan(nasabah.nama, nominal, bank.nama),
                    tipe = TipeNotifikasi.PENCAIRAN,
                    refId = t.id,
                )
            }
    }

    override fun daftarMenunggu(batas: Int): Flow<List<Transaksi>> = semua.map { list ->
        list.filter { it.jenis == JenisTransaksi.PENCAIRAN && it.status == StatusTransaksi.MENUNGGU_VALIDASI }
            .sortedBy { it.tanggal }
            .take(batas)
    }

    override suspend fun setujui(transaksiId: String, petugas: User) {
        val t = cariPengajuanMenunggu(transaksiId)
        val saldo = users.getUser(t.nasabahId)?.saldo ?: 0
        if (saldo < t.nominal) throw OperasiGagalException("Saldo nasabah tidak mencukupi")
        ganti(t.copy(status = StatusTransaksi.BERHASIL, petugas = petugas.nama))
        users.ubahSaldo(t.nasabahId, -t.nominal)
        val namaBank = DummyData.bankSampah.firstOrNull { it.id == t.bankSampahId }?.nama ?: "Bank Sampah"
        notifikasi.tambah(
            uid = t.nasabahId,
            judul = "Pencairan disetujui",
            isi = "Pencairan ${formatRupiah(t.nominal)} disetujui. Ambil uang di $namaBank.",
            tipe = TipeNotifikasi.PENCAIRAN,
            refId = t.id,
        )
    }

    override suspend fun tolak(transaksiId: String, petugas: User, alasan: String) {
        val t = cariPengajuanMenunggu(transaksiId)
        ganti(t.copy(status = StatusTransaksi.DITOLAK, petugas = petugas.nama, alasanDitolak = alasan))
        notifikasi.tambah(
            uid = t.nasabahId,
            judul = "Pencairan ditolak",
            isi = "Pencairan ${formatRupiah(t.nominal)} ditolak: $alasan",
            tipe = TipeNotifikasi.PENCAIRAN,
            refId = t.id,
        )
    }

    // ---------- Dipakai FakeTiketRepository ----------

    /** Catat setoran yang sudah ditimbang petugas (status BERHASIL) dan beri tahu nasabah. */
    fun catatSetoran(
        nasabah: User,
        nominal: Long,
        rincian: List<ItemSetor>,
        bankSampahId: String,
        petugas: String,
        keterangan: String,
        tiketId: String? = null,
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
            tiketId = tiketId,
        ),
    ).also {
        notifikasi.tambah(
            uid = nasabah.id,
            judul = "Setoran dikonfirmasi",
            isi = "Setoran dikonfirmasi: +${formatRupiah(nominal)}",
            tipe = TipeNotifikasi.SETOR,
            refId = tiketId,
        )
    }

    // Ambil pengajuan yang masih menunggu; gagal jika tidak ada atau sudah diproses petugas lain.
    private fun cariPengajuanMenunggu(id: String): Transaksi {
        val t = semua.value.firstOrNull { it.id == id } ?: throw OperasiGagalException("Pengajuan tidak ditemukan")
        if (t.jenis != JenisTransaksi.PENCAIRAN || t.status != StatusTransaksi.MENUNGGU_VALIDASI) {
            throw OperasiGagalException("Pengajuan sudah diproses petugas lain")
        }
        return t
    }

    // Timpa transaksi lama dengan versi barunya (id sama).
    private fun ganti(transaksi: Transaksi) {
        semua.update { list -> list.map { if (it.id == transaksi.id) transaksi else it } }
    }

    // Tambahkan transaksi baru ke daftar.
    private fun tambah(transaksi: Transaksi): Transaksi {
        semua.update { it + transaksi }
        return transaksi
    }

    // Buat id berurutan, mis. "t-009".
    private fun idBaru(): String {
        nomorUrut += 1
        return "t-" + nomorUrut.toString().padStart(3, '0')
    }

    // Waktu saat ini dalam format teks yang dipakai data transaksi.
    private fun waktuSekarang(): String = sekarang().format(FORMAT_WAKTU)

    // Format waktu yang dipakai semua data: "2026-11-18 10:15".
    private companion object {
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
