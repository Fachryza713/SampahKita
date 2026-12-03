package com.sampahkita.app.data.remote

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.ui.common.formatRupiah
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Pencairan = dokumen `transaksi` berjenis PENCAIRAN. */
class FirestorePencairanRepository(private val db: FirebaseFirestore) : PencairanRepository {

    private val koleksi get() = db.collection(FirestorePaths.TRANSAKSI)

    override fun pengajuanSaya(nasabahId: String): Flow<List<Transaksi>> =
        // Hanya filter kesamaan (tanpa orderBy) sehingga tidak butuh indeks komposit; urut di HP.
        koleksi.whereEqualTo(Field.USER_ID, nasabahId)
            .whereEqualTo(Field.JENIS, JenisTransaksi.PENCAIRAN.name)
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() }.sortedByDescending { it.tanggal } }

    override suspend fun ajukan(nasabah: User, nominal: Long, bank: BankSampah) {
        koleksi.document().set(
            TransaksiDto(
                userId = nasabah.id,
                userNama = nasabah.nama,
                jenis = JenisTransaksi.PENCAIRAN.name,
                nominal = nominal,
                status = StatusTransaksiFirestore.MENUNGGU.name,
                keterangan = "Pencairan tunai di ${bank.nama}",
                bankSampahId = bank.id,
            ),
        ).tungguTulis()
    }

    override fun daftarMenunggu(): Flow<List<Transaksi>> =
        koleksi.whereEqualTo(Field.JENIS, JenisTransaksi.PENCAIRAN.name)
            .whereEqualTo(Field.STATUS, StatusTransaksiFirestore.MENUNGGU.name)
            .orderBy(Field.CREATED_AT, Query.Direction.ASCENDING)
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() } }

    override suspend fun setujui(transaksiId: String, petugas: User) {
        val ref = koleksi.document(transaksiId)
        db.runTransaction { tx ->
            // 1. Masih menunggu.
            val t = tx.pengajuanMenunggu(ref)
            // 2. Saldo nasabah cukup.
            val userRef = db.collection(FirestorePaths.USERS).document(t.userId)
            val nasabah = tx.get(userRef).toObject<UserDto>()
                ?: throw OperasiGagalException("Data nasabah tidak ditemukan")
            if (nasabah.saldo < t.nominal) throw OperasiGagalException("Saldo nasabah tidak mencukupi")
            val namaBank = t.bankSampahId.takeIf { it.isNotBlank() }
                ?.let { tx.get(db.collection(FirestorePaths.BANK_SAMPAH).document(it)).getString(Field.NAMA) }
                ?: "Bank Sampah"

            // 3. Saldo berkurang, transaksi disetujui.
            tx.update(
                userRef,
                mapOf(Field.SALDO to nasabah.saldo - t.nominal, Field.UPDATED_AT to FieldValue.serverTimestamp()),
            )
            tx.update(
                ref,
                mapOf(
                    Field.STATUS to StatusTransaksiFirestore.DISETUJUI.name,
                    Field.PETUGAS_ID to petugas.id,
                    Field.PETUGAS_NAMA to petugas.nama,
                    Field.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            // 4. Notifikasi nasabah.
            tx.notifikasi(
                t.userId,
                NotifikasiDto(
                    judul = "Pencairan disetujui",
                    isi = "Pencairan ${formatRupiah(t.nominal)} disetujui. Ambil uang di $namaBank.",
                    tipe = TipeNotifikasi.PENCAIRAN.name,
                    refId = transaksiId,
                ),
            )
        }.await()
    }

    override suspend fun tolak(transaksiId: String, petugas: User, alasan: String) {
        val ref = koleksi.document(transaksiId)
        // Transaksi agar tidak menimpa pengajuan yang baru saja disetujui petugas lain.
        db.runTransaction { tx ->
            val t = tx.pengajuanMenunggu(ref)
            tx.update(
                ref,
                mapOf(
                    Field.STATUS to StatusTransaksiFirestore.DITOLAK.name,
                    Field.ALASAN_TOLAK to alasan,
                    Field.PETUGAS_ID to petugas.id,
                    Field.PETUGAS_NAMA to petugas.nama,
                    Field.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            tx.notifikasi(
                t.userId,
                NotifikasiDto(
                    judul = "Pencairan ditolak",
                    isi = "Pencairan ${formatRupiah(t.nominal)} ditolak: $alasan",
                    tipe = TipeNotifikasi.PENCAIRAN.name,
                    refId = transaksiId,
                ),
            )
        }.await()
    }

    /** Baca pengajuan; gagal jika bukan pencairan yang masih menunggu. */
    private fun Transaction.pengajuanMenunggu(ref: DocumentReference): TransaksiDto {
        val t = get(ref).toObject<TransaksiDto>() ?: throw OperasiGagalException("Pengajuan tidak ditemukan")
        if (t.jenis != JenisTransaksi.PENCAIRAN.name || t.status != StatusTransaksiFirestore.MENUNGGU.name) {
            throw OperasiGagalException("Pengajuan sudah diproses petugas lain")
        }
        return t
    }

    private fun Transaction.notifikasi(uid: String, notif: NotifikasiDto) {
        set(db.collection(FirestorePaths.notifikasi(uid)).document(), notif)
    }
}
