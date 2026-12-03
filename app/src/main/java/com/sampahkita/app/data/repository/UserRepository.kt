package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Baca profil user. Saldo dan total kg TIDAK diubah lewat sini: hanya di dalam
 * transaksi konfirmasi setoran / persetujuan pencairan.
 */
interface UserRepository {
    fun user(id: String): Flow<User?>

    suspend fun getUser(id: String): User?
}
