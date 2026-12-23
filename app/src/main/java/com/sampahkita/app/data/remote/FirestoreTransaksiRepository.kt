package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.repository.TransaksiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date

/** Query di sini memakai indeks komposit di `firestore.indexes.json`. */
class FirestoreTransaksiRepository(private val db: FirebaseFirestore) : TransaksiRepository {

    private val koleksi get() = db.collection(FirestorePaths.TRANSAKSI)

    override fun riwayat(userId: String, batas: Int): Flow<List<Transaksi>> =
        koleksi.whereEqualTo(Field.USER_ID, userId)
            .orderBy(Field.CREATED_AT, Query.Direction.DESCENDING)
            .limit(batas.toLong())
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() } }

    override fun setoranUnit(bankSampahId: String, tanggal: LocalDate): Flow<List<Transaksi>> {
        val zona = ZoneId.systemDefault()
        val mulai = Timestamp(Date.from(tanggal.atStartOfDay(zona).toInstant()))
        val sampai = Timestamp(Date.from(tanggal.plusDays(1).atStartOfDay(zona).toInstant()))
        return koleksi.whereEqualTo(Field.BANK_SAMPAH_ID, bankSampahId)
            .whereEqualTo(Field.JENIS, JenisTransaksi.SETOR.name)
            .whereGreaterThanOrEqualTo(Field.CREATED_AT, mulai)
            .whereLessThan(Field.CREATED_AT, sampai)
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TransaksiDto>().map { it.toDomain() } }
    }

    override fun transaksiUnitBulan(bankSampahId: String, bulan: YearMonth): Flow<List<Transaksi>> {
        val zona = ZoneId.systemDefault()
        val mulai = Timestamp(Date.from(bulan.atDay(1).atStartOfDay(zona).toInstant()))
        val sampai = Timestamp(Date.from(bulan.plusMonths(1).atDay(1).atStartOfDay(zona).toInstant()))
        return koleksi.whereEqualTo(Field.BANK_SAMPAH_ID, bankSampahId)
            .whereGreaterThanOrEqualTo(Field.CREATED_AT, mulai)
            .whereLessThan(Field.CREATED_AT, sampai)
            .snapshotFlow()
            .map { snapshot ->
                snapshot.toObjects<TransaksiDto>()
                    .map { it.toDomain() }
                    .filter { it.status == StatusTransaksi.BERHASIL }
            }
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
