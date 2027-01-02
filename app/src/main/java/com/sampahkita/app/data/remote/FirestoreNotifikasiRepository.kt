package com.sampahkita.app.data.remote

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.remote.dto.NotifikasiDto
import com.sampahkita.app.data.repository.BATAS_HITUNG_BELUM_DIBACA
import com.sampahkita.app.data.repository.NotifikasiRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Batas jumlah tulis dalam satu WriteBatch Firestore. */
private const val MAKS_TULIS_PER_BATCH = 500

/** Jendela dokumen terbaru yang dipantau untuk pop-up sistem. */
private const val BATAS_PANTAU_POPUP = 20L

/** Query di sini cukup indeks satu field (otomatis), tanpa indeks komposit. */
class FirestoreNotifikasiRepository(private val db: FirebaseFirestore) : NotifikasiRepository {

    // Lokasi kotak masuk notifikasi milik satu pengguna di Firestore.
    private fun koleksi(uid: String) = db.collection(FirestorePaths.notifikasi(uid))

    // Query notifikasi terbaru dulu, dibatasi [batas] dokumen.
    private fun terbaru(uid: String, batas: Long) =
        koleksi(uid).orderBy(Field.CREATED_AT, Query.Direction.DESCENDING).limit(batas)

    override fun notifikasi(uid: String, batas: Int): Flow<List<Notifikasi>> =
        terbaru(uid, batas.toLong()).snapshotFlow()
            .map { snapshot -> snapshot.toObjects<NotifikasiDto>().map { it.toDomain() } }

    override fun jumlahBelumDibaca(uid: String): Flow<Int> =
        koleksi(uid).whereEqualTo(Field.DIBACA, false)
            .limit(BATAS_HITUNG_BELUM_DIBACA.toLong())
            .snapshotFlow()
            .map { it.size() }

    override fun notifikasiBaru(uid: String): Flow<Notifikasi> = callbackFlow {
        val pemilah = PemilahNotifikasiBaru()
        // INCLUDE: agar tahu kapan snapshot pertama dari server tiba (lihat PemilahNotifikasiBaru).
        val registration = terbaru(uid, BATAS_PANTAU_POPUP)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot != null -> {
                        val dokumen = snapshot.documents.map { d ->
                            PemilahNotifikasiBaru.Dokumen(
                                id = d.id,
                                dibuat = d.getTimestamp(Field.CREATED_AT)?.toInstant(),
                                tulisanLokal = d.metadata.hasPendingWrites(),
                            )
                        }
                        val baru = pemilah.pilah(dokumen, snapshot.metadata.isFromCache).toSet()
                        // Yang paling lama dulu, agar pop-up terakhir = notifikasi terbaru.
                        snapshot.documents.filter { it.id in baru }.asReversed()
                            .mapNotNull { it.toObject<NotifikasiDto>()?.toDomain() }
                            .forEach { trySend(it) }
                    }
                }
            }
        awaitClose { registration.remove() }
    }

    override fun tandaiDibaca(uid: String, id: String) {
        koleksi(uid).document(id).update(Field.DIBACA, true)
            .addOnFailureListener { Log.w(TAG, "Gagal menandai dibaca", it) }
    }

    override suspend fun tandaiSemuaDibaca(uid: String) {
        // Offline: get() memakai cache, dan batch diantre sampai online.
        val belumDibaca = koleksi(uid).whereEqualTo(Field.DIBACA, false).get().await().documents
        belumDibaca.chunked(MAKS_TULIS_PER_BATCH).forEach { bagian ->
            val batch = db.batch()
            bagian.forEach { batch.update(it.reference, Field.DIBACA, true) }
            batch.commit().tungguTulis()
        }
    }

    override fun hapus(uid: String, id: String) {
        koleksi(uid).document(id).delete()
            .addOnFailureListener { Log.w(TAG, "Gagal menghapus notifikasi", it) }
    }

    // Label Logcat untuk file ini.
    private companion object {
        const val TAG = "NotifikasiRepo"
    }
}
