package com.sampahkita.app.data.fake

import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.dummy.AkunDemo
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.UserRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * Autentikasi palsu berbasis [DummyData] untuk preview/uji (USE_FAKE_DATA).
 * Sesi dan akun yang didaftarkan hanya di memori: hilang saat aplikasi ditutup.
 * Sesi asli disimpan Firebase Auth.
 */
class FakeAuthRepository(
    private val userRepository: UserRepository,
    /** Jeda simulasi jaringan; 0 di unit test. */
    private val jedaMs: Long = 800,
) : AuthRepository {

    private val userId = MutableStateFlow<String?>(null)

    /** Akun yang didaftarkan lewat [register] selama aplikasi berjalan. */
    private val akunBaru = MutableStateFlow<List<AkunDemo>>(emptyList())

    private val semuaAkun: List<AkunDemo> get() = DummyData.akun + akunBaru.value

    /** Selalu berisi data user terbaru (mis. saldo setelah setoran). */
    override val currentUser: Flow<User?> =
        combine(userId, userRepository.semuaUser, akunBaru) { id, users, baru ->
            id?.let { users.firstOrNull { u -> u.id == it } ?: baru.firstOrNull { a -> a.user.id == it }?.user }
        }

    override suspend fun login(identifier: String, password: String): Result<User> {
        delay(jedaMs) // agar loading terlihat
        val id = identifier.trim()
        val akun = semuaAkun.firstOrNull {
            it.user.username.equals(id, ignoreCase = true) ||
                it.user.email.equals(id, ignoreCase = true)
        }
        if (akun == null || akun.password != password) {
            return Result.failure(AuthException("Username/email atau password salah"))
        }
        userId.value = akun.user.id
        return Result.success(userRepository.getUser(akun.user.id) ?: akun.user)
    }

    override suspend fun loginWithGoogle(): Result<User> {
        // TODO: ganti dengan Credential Manager + Firebase Auth
        delay(jedaMs)
        val id = DummyData.nasabah.id
        userId.value = id
        return Result.success(userRepository.getUser(id) ?: DummyData.nasabah)
    }

    override suspend fun register(data: DataPendaftaran): Result<User> {
        delay(jedaMs)
        val username = data.username.lowercase()
        if (semuaAkun.any { it.user.email.equals(data.email, ignoreCase = true) }) {
            return Result.failure(AuthException("Email sudah terdaftar, silakan masuk"))
        }
        if (semuaAkun.any { it.user.username == username }) {
            return Result.failure(AuthException(PESAN_USERNAME_DIPAKAI))
        }
        val user = User(
            id = "u-baru-${akunBaru.value.size + 1}",
            nama = data.nama,
            username = username,
            email = data.email,
            role = Role.NASABAH,
            saldo = 0,
            totalKg = 0.0,
        )
        akunBaru.update { it + AkunDemo(user, data.password) }
        userId.value = user.id
        return Result.success(user)
    }

    override suspend fun cekUsernameTersedia(username: String): Result<Boolean> {
        delay(jedaMs / 4)
        return Result.success(semuaAkun.none { it.user.username == username.lowercase() })
    }

    override suspend fun logout() {
        userId.value = null
    }
}
