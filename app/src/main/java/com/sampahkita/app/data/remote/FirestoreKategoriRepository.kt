package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.remote.dto.HargaDto
import com.sampahkita.app.data.remote.dto.KategoriDto
import com.sampahkita.app.data.repository.KategoriRepository
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Kategori ada di `kategori/{id}`, harganya per Bank Sampah di `bankSampah/{bankId}/harga/{kategoriId}`.
 * @param scope umur aplikasi, untuk membagikan listener ke semua layar.
 * @param uidSaatIni petugas yang login, dicatat di `harga.updatedBy`.
 */
class FirestoreKategoriRepository(
    private val db: FirebaseFirestore,
    private val scope: CoroutineScope,
    private val uidSaatIni: () -> String?,
) : KategoriRepository {

    /** Daftar kategori jarang berubah: satu listener untuk semua layar. */
    private val semuaKategori = ListenerBersama(scope) {
        db.collection(FirestorePaths.KATEGORI).orderBy(Field.URUTAN).snapshotFlow()
            .map { it.toObjects<KategoriDto>() }
    }

    /** Satu listener harga per Bank Sampah, dipakai bersama layar yang menampilkan unit yang sama. */
    private val hargaPerBank = ConcurrentHashMap<String, ListenerBersama<Map<String, Long>>>()

    // Harga hari ini di satu Bank Sampah (kategoriId ke harga), dipantau real-time dan dibagi ke semua layar.
    private fun harga(bankSampahId: String): Flow<Map<String, Long>> =
        hargaPerBank.getOrPut(bankSampahId) {
            ListenerBersama(scope) {
                db.collection(FirestorePaths.harga(bankSampahId)).snapshotFlow()
                    .map { snapshot -> snapshot.toObjects<HargaDto>().associate { it.id to it.hargaPerKg } }
            }
        }.asFlow()

    override fun kategori(bankSampahId: String?): Flow<List<KategoriSampah>> {
        val kategori = semuaKategori.asFlow()
        if (bankSampahId == null) return kategori.map { list -> list.map { it.toDomain(hargaPerKg = 0) } }

        // Kategori yang belum diberi harga oleh unit ini tampil Rp0 (petugas bisa mengisinya).
        return combine(kategori, harga(bankSampahId)) { list, h -> list.map { it.toDomain(hargaPerKg = h[it.id] ?: 0) } }
    }

    override suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>) {
        if (harga.isEmpty()) return
        val uid = uidSaatIni()
        val koleksi = db.collection(FirestorePaths.harga(bankSampahId))
        val batch = db.batch()
        harga.forEach { (kategoriId, hargaPerKg) ->
            batch.set(koleksi.document(kategoriId), HargaDto(hargaPerKg = hargaPerKg, updatedBy = uid))
        }
        batch.commit().tungguTulis()
    }
}
