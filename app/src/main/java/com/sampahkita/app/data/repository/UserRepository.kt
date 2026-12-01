package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    val semuaUser: Flow<List<User>>

    fun user(id: String): Flow<User?>

    suspend fun getUser(id: String): User?

    /**
     * Ubah saldo dan total kg nasabah.
     * @param nominal positif untuk setoran, negatif untuk pencairan.
     */
    suspend fun ubahSaldo(userId: String, nominal: Long, tambahKg: Double = 0.0)
}
