package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.data.repository.bulatkanKg
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Data user di memori, diawali dari [DummyData]. */
class FakeUserRepository : UserRepository {

    private val users = MutableStateFlow(DummyData.akun.map { it.user }.associateBy { it.id })

    val semuaUser: Flow<List<User>> = users.map { it.values.toList() }

    override fun user(id: String): Flow<User?> = users.map { it[id] }

    override suspend fun getUser(id: String): User? = users.value[id]

    /**
     * Hanya untuk repository palsu lain (setoran/pencairan), meniru update saldo di transaksi Firestore.
     * @param nominal positif untuk setoran, negatif untuk pencairan.
     */
    fun ubahSaldo(userId: String, nominal: Long, tambahKg: Double = 0.0) {
        users.update { map ->
            val u = map[userId] ?: return@update map
            map + (userId to u.copy(saldo = u.saldo + nominal, totalKg = bulatkanKg(u.totalKg + tambahKg)))
        }
    }
}
