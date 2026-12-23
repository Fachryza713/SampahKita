package com.sampahkita.app.data.remote

import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.remote.dto.FotoProfilDto
import com.sampahkita.app.data.remote.dto.UserDto
import com.sampahkita.app.data.remote.dto.UsernameDto
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Upload foto (≤ 200 KB) butuh lebih lama dari penulisan biasa sebelum dianggap diantre. */
private const val BATAS_TUNGGU_FOTO_MS = 15_000L

class FirestoreUserRepository(private val db: FirebaseFirestore) : UserRepository {

    override fun user(id: String): Flow<User?> =
        db.collection(FirestorePaths.USERS).document(id).snapshotFlow()
            .map { it.toObject<UserDto>()?.toDomain() }

    override fun daftarNasabah(): Flow<List<User>> =
        db.collection(FirestorePaths.USERS)
            .whereEqualTo(Field.ROLE, Role.NASABAH.name)
            .snapshotFlow()
            .map { snap -> snap.toObjects<UserDto>().map { it.toDomain() }.sortedBy { it.nama } }

    override suspend fun ubahProfil(uid: String, nama: String, noHp: String, usernameBaru: String?) {
        val userRef = db.collection(FirestorePaths.USERS).document(uid)
        val ubahan = mapOf(
            Field.NAMA to nama,
            Field.NO_HP to noHp,
            Field.UPDATED_AT to FieldValue.serverTimestamp(),
        )
        if (usernameBaru == null) {
            // Tanpa transaksi: tetap bisa disimpan saat offline (diantre).
            userRef.update(ubahan).tungguTulis()
            return
        }

        val baru = usernameBaru.lowercase()
        db.runTransaction { tx ->
            // Semua baca dulu, baru tulis (syarat runTransaction).
            val user = tx.get(userRef).toObject<UserDto>()
                ?: throw OperasiGagalException("Data akun tidak ditemukan")
            val baruRef = db.document(FirestorePaths.username(baru))
            val baruSnap = tx.get(baruRef)
            if (baruSnap.exists() && baruSnap.getString(Field.UID) != uid) {
                throw OperasiGagalException(PESAN_USERNAME_DIPAKAI)
            }
            val lama = user.username.lowercase()
            // Hapus klaim lama hanya jika memang milik akun ini (akun lama bisa belum punya dokumen).
            val lamaRef = db.document(FirestorePaths.username(lama))
                .takeIf { lama.isNotBlank() && lama != baru }
                ?.takeIf { tx.get(it).getString(Field.UID) == uid }

            if (!baruSnap.exists()) tx.set(baruRef, UsernameDto(uid = uid, email = user.email))
            lamaRef?.let { tx.delete(it) }
            tx.update(userRef, ubahan + (Field.USERNAME to baru))
        }.await()
    }

    override suspend fun simpanFcmToken(uid: String, token: String) {
        db.collection(FirestorePaths.USERS).document(uid).update(Field.FCM_TOKEN, token).tungguTulis()
    }

    override suspend fun uploadFoto(uid: String, jpeg: ByteArray) {
        val foto = FotoProfilDto(foto = Blob.fromBytes(jpeg), mime = MIME_JPEG, ukuranByte = jpeg.size.toLong())
        db.batch()
            .set(db.collection(FirestorePaths.FOTO_PROFIL).document(uid), foto)
            .update(
                db.collection(FirestorePaths.USERS).document(uid),
                mapOf(Field.FOTO_VERSI to System.currentTimeMillis(), Field.UPDATED_AT to FieldValue.serverTimestamp()),
            )
            .commit()
            .tungguTulis(BATAS_TUNGGU_FOTO_MS)
    }

    override suspend fun hapusFoto(uid: String) {
        db.batch()
            .delete(db.collection(FirestorePaths.FOTO_PROFIL).document(uid))
            .update(
                db.collection(FirestorePaths.USERS).document(uid),
                mapOf(Field.FOTO_VERSI to null, Field.UPDATED_AT to FieldValue.serverTimestamp()),
            )
            .commit()
            .tungguTulis()
    }

    override fun fotoProfil(uid: String): Flow<ByteArray?> =
        db.collection(FirestorePaths.FOTO_PROFIL).document(uid).snapshotFlow()
            .map { it.getBlob(Field.FOTO)?.toBytes() }

    private companion object {
        const val MIME_JPEG = "image/jpeg"
    }
}
