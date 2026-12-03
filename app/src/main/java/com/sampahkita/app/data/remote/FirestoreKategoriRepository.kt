package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.repository.KategoriRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Kategori ada di `kategori/{id}`, harganya per Bank Sampah di `bankSampah/{bankId}/harga/{kategoriId}`.
 * @param uidSaatIni petugas yang login, dicatat di `harga.updatedBy`.
 */
class FirestoreKategoriRepository(
    private val db: FirebaseFirestore,
    private val uidSaatIni: () -> String?,
) : KategoriRepository {

    override fun kategori(bankSampahId: String?): Flow<List<KategoriSampah>> {
        val kategori = db.collection(FirestorePaths.KATEGORI).orderBy(Field.URUTAN).snapshotFlow()
            .map { it.toObjects<KategoriDto>() }
        if (bankSampahId == null) return kategori.map { list -> list.map { it.toDomain(hargaPerKg = 0) } }

        val harga = db.collection(FirestorePaths.harga(bankSampahId)).snapshotFlow()
            .map { snapshot -> snapshot.toObjects<HargaDto>().associate { it.id to it.hargaPerKg } }
        // Kategori yang belum diberi harga oleh unit ini tampil Rp0 (petugas bisa mengisinya).
        return combine(kategori, harga) { list, h -> list.map { it.toDomain(hargaPerKg = h[it.id] ?: 0) } }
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
