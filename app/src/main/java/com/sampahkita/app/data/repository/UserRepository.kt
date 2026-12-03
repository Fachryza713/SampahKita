package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Baca dan ubah profil user. Saldo dan total kg TIDAK diubah lewat sini: hanya di dalam
 * transaksi konfirmasi setoran / persetujuan pencairan.
 */
interface UserRepository {
    fun user(id: String): Flow<User?>

    suspend fun getUser(id: String): User?

    /**
     * Simpan nama dan no. HP (sudah divalidasi & dinormalisasi). Jika [usernameBaru] tidak null,
     * username ikut diganti dalam satu transaksi: klaim `usernames/{baru}`, lepas `usernames/{lama}`.
     *
     * @throws OperasiGagalException jika username baru sudah dipakai akun lain.
     */
    suspend fun ubahProfil(uid: String, nama: String, noHp: String, usernameBaru: String? = null)

    /** Simpan token FCM HP ini ke `users/{uid}.fcmToken` (untuk push lewat Cloud Functions nanti). */
    suspend fun simpanFcmToken(uid: String, token: String)
}
