package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreUserRepository(private val db: FirebaseFirestore) : UserRepository {

    override fun user(id: String): Flow<User?> =
        db.collection(FirestorePaths.USERS).document(id).snapshotFlow()
            .map { it.toObject<UserDto>()?.toDomain() }

    override suspend fun getUser(id: String): User? =
        db.collection(FirestorePaths.USERS).document(id).get().await().toObject<UserDto>()?.toDomain()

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
}
