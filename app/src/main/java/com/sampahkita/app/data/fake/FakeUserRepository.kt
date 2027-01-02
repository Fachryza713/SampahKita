package com.sampahkita.app.data.fake

import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.data.repository.bulatkanJumlah
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Data user di memori, diawali dari [DummyData]. */
class FakeUserRepository : UserRepository {

    private val users = MutableStateFlow(DummyData.akun.map { it.user }.associateBy { it.id })

    /** uid → bytes JPEG foto profil (pengganti koleksi fotoProfil). */
    private val foto = MutableStateFlow<Map<String, ByteArray>>(emptyMap())

    val semuaUser: Flow<List<User>> = users.map { it.values.toList() }

    override fun user(id: String): Flow<User?> = users.map { it[id] }

    // Ambil profil sekali (tanpa memantau perubahan).
    suspend fun getUser(id: String): User? = users.value[id]

    override suspend fun ubahProfil(uid: String, nama: String, noHp: String, usernameBaru: String?) {
        val baru = usernameBaru?.lowercase()
        if (baru != null && users.value.values.any { it.id != uid && it.username.equals(baru, ignoreCase = true) }) {
            throw OperasiGagalException(PESAN_USERNAME_DIPAKAI)
        }
        if (uid !in users.value) throw OperasiGagalException("Data akun tidak ditemukan")
        users.update { map ->
            val u = map[uid] ?: return@update map
            map + (uid to u.copy(nama = nama, noHp = noHp, username = baru ?: u.username))
        }
    }

    /** Tidak ada FCM di data palsu. */
    override suspend fun simpanFcmToken(uid: String, token: String) = Unit

    override suspend fun uploadFoto(uid: String, jpeg: ByteArray) {
        if (uid !in users.value) throw OperasiGagalException("Data akun tidak ditemukan")
        foto.update { it + (uid to jpeg.copyOf()) }
        users.update { map ->
            val u = map[uid] ?: return@update map
            // Versi selalu naik walau diganti dua kali dalam milidetik yang sama (kunci cache berubah).
            val versi = maxOf(System.currentTimeMillis(), (u.fotoVersi ?: 0) + 1)
            map + (uid to u.copy(fotoVersi = versi))
        }
    }

    override suspend fun hapusFoto(uid: String) {
        foto.update { it - uid }
        users.update { map ->
            val u = map[uid] ?: return@update map
            map + (uid to u.copy(fotoVersi = null))
        }
    }

    override fun fotoProfil(uid: String): Flow<ByteArray?> = foto.map { it[uid] }.distinctUntilChanged()

    /**
     * Hanya untuk repository palsu lain (setoran/pencairan), meniru update saldo di transaksi Firestore.
     * @param nominal positif untuk setoran, negatif untuk pencairan.
     */
    fun ubahSaldo(userId: String, nominal: Long, tambahKg: Double = 0.0, tambahLiter: Double = 0.0) {
        users.update { map ->
            val u = map[userId] ?: return@update map
            val baru = u.copy(
                saldo = u.saldo + nominal,
                totalKg = bulatkanJumlah(u.totalKg + tambahKg),
                totalLiter = bulatkanJumlah(u.totalLiter + tambahLiter),
            )
            map + (userId to baru)
        }
    }
}
