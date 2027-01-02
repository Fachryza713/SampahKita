package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.domain.batasWaktu
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Query di sini memakai indeks komposit di `firestore.indexes.json`. */
class FirestoreTransaksiRepository(private val db: FirebaseFirestore) : TransaksiRepository {

    private val koleksi get() = db.collection(FirestorePaths.TRANSAKSI)

    override fun riwayat(userId: String, batas: Int): Flow<List<Transaksi>> =
        koleksi.whereEqualTo(Field.USER_ID, userId)
            .orderBy(Field.CREATED_AT, Query.Direction.DESCENDING)
            .limit(batas.toLong())
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() } }

    override fun setoranNasabah(userId: String, mulai: LocalDate, selesai: LocalDate): Flow<List<Transaksi>> =
        // DESCENDING wajib: indeks (userId, jenis, createdAt) hanya ada dalam urutan itu.
        koleksi.whereEqualTo(Field.USER_ID, userId)
            .setoranPada(mulai, selesai, Query.Direction.DESCENDING)

    override fun setoranUnit(bankSampahId: String, mulai: LocalDate, selesai: LocalDate): Flow<List<Transaksi>> =
        koleksi.whereEqualTo(Field.BANK_SAMPAH_ID, bankSampahId)
            .setoranPada(mulai, selesai, Query.Direction.ASCENDING)

    // Lanjutkan query: hanya setoran di antara dua tanggal, lalu pantau real-time. Dipakai halaman rekap.
    private fun Query.setoranPada(mulai: LocalDate, selesai: LocalDate, arah: Query.Direction): Flow<List<Transaksi>> {
        val batas = batasWaktu(mulai, selesai, ZoneId.systemDefault())
        return whereEqualTo(Field.JENIS, JenisTransaksi.SETOR.name)
            .whereGreaterThanOrEqualTo(Field.CREATED_AT, Timestamp(Date.from(batas.mulai)))
            .whereLessThan(Field.CREATED_AT, Timestamp(Date.from(batas.sebelum)))
            .orderBy(Field.CREATED_AT, arah)
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() } }
    }

    override suspend fun cariTransaksi(userId: String, transaksiId: String?, tiketId: String?): Transaksi? {
        val dto = when {
            transaksiId != null -> koleksi.document(transaksiId).get().await().toObject<TransaksiDto>()
            // Security Rules: query nasabah wajib memfilter userId. Dua filter kesamaan: tanpa indeks komposit.
            tiketId != null -> koleksi.whereEqualTo(Field.USER_ID, userId)
                .whereEqualTo(Field.TIKET_ID, tiketId)
                .limit(1)
                .get().await()
                .toObjects<TransaksiDto>().firstOrNull()
            else -> null
        }
        return dto?.takeIf { it.userId == userId }?.toDomain()
    }
}
