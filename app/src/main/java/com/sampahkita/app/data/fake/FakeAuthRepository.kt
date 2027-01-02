package com.sampahkita.app.data.fake

import android.app.Activity
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataLengkapiProfil
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.ISI_NOTIF_PASSWORD_DIUBAH
import com.sampahkita.app.data.auth.PESAN_PASSWORD_LAMA_SALAH
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.dummy.AkunDemo
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Autentikasi palsu berbasis [DummyData] untuk preview/uji (USE_FAKE_DATA).
 * Sesi dan akun yang didaftarkan hanya di memori: hilang saat aplikasi ditutup.
 * Sesi asli disimpan Firebase Auth.
 */
class FakeAuthRepository(
    private val userRepository: FakeUserRepository,
    /** Jeda simulasi jaringan; 0 di unit test. */
    private val jedaMs: Long = 800,
    /** Tempat notifikasi selamat datang & ubah password; null = tidak dibuat. */
    private val notifikasi: FakeNotifikasiRepository? = null,
) : AuthRepository {

    private val userId = MutableStateFlow<String?>(null)

    /** Akun Google palsu yang sudah masuk tapi belum melengkapi profil. */
    private val googleTanpaProfil = MutableStateFlow<StatusSesi.PerluLengkapiProfil?>(null)

    /**
     * Akun yang didaftarkan lewat [register] atau [lengkapiProfil] selama aplikasi berjalan.
     * Akun Google tidak punya password (string kosong).
     */
    private val akunBaru = MutableStateFlow<List<AkunDemo>>(emptyList())

    private val semuaAkun: List<AkunDemo> get() = DummyData.akun + akunBaru.value

    /** userId → password yang sudah diganti lewat [ubahPassword]. */
    private val passwordDiganti = MutableStateFlow<Map<String, String>>(emptyMap())

    private val AkunDemo.passwordSaatIni: String get() = passwordDiganti.value[user.id] ?: password

    /** Selalu berisi data user terbaru (mis. saldo setelah setoran). */
    override val statusSesi: Flow<StatusSesi> =
        combine(userId, googleTanpaProfil, userRepository.semuaUser, akunBaru) { id, google, users, baru ->
            val user = id?.let { users.firstOrNull { u -> u.id == it } ?: baru.firstOrNull { a -> a.user.id == it }?.user }
            when {
                user != null -> StatusSesi.Masuk(user)
                google != null -> google
                else -> StatusSesi.BelumMasuk
            }
        }

    override val currentUser: Flow<User?> = statusSesi.map { (it as? StatusSesi.Masuk)?.user }

    override suspend fun login(identifier: String, password: String): Result<User> {
        delay(jedaMs) // agar loading terlihat
        val id = identifier.trim()
        val akun = semuaAkun.firstOrNull {
            val u = it.terbaru()
            u.username.equals(id, ignoreCase = true) || u.email.equals(id, ignoreCase = true)
        }
        if (akun == null || akun.passwordSaatIni.isEmpty() || akun.passwordSaatIni != password) {
            return Result.failure(AuthException("Username/email atau password salah"))
        }
        userId.value = akun.user.id
        return Result.success(userRepository.getUser(akun.user.id) ?: akun.user)
    }

    /** Tanpa pemilih akun: selalu memakai satu akun Google palsu ([EMAIL_GOOGLE]). */
    override suspend fun masukDenganGoogle(activity: Activity): Result<HasilGoogle> = masukGoogleSimulasi()

    /** Isi [masukDenganGoogle]; terpisah agar bisa diuji tanpa Activity. */
    internal suspend fun masukGoogleSimulasi(): Result<HasilGoogle> {
        delay(jedaMs)
        val akun = semuaAkun.firstOrNull { it.user.email.equals(EMAIL_GOOGLE, ignoreCase = true) }
        if (akun != null) {
            userId.value = akun.user.id
            return Result.success(HasilGoogle.SudahPunyaProfil(akun.terbaru()))
        }
        // Akun Google baru: masuk, tapi profil belum ada.
        googleTanpaProfil.value = StatusSesi.PerluLengkapiProfil(uid = UID_GOOGLE, email = EMAIL_GOOGLE, namaGoogle = NAMA_GOOGLE)
        return Result.success(HasilGoogle.PerluLengkapiProfil(email = EMAIL_GOOGLE, namaGoogle = NAMA_GOOGLE))
    }

    override suspend fun lengkapiProfil(data: DataLengkapiProfil): Result<User> {
        delay(jedaMs)
        val google = googleTanpaProfil.value
            ?: return Result.failure(AuthException("Sesi berakhir, silakan masuk lagi"))
        val username = data.username.lowercase()
        if (semuaAkun.any { it.terbaru().username == username }) {
            return Result.failure(AuthException(PESAN_USERNAME_DIPAKAI))
        }
        val user = User(
            id = google.uid,
            nama = data.nama,
            username = username,
            email = google.email,
            role = Role.NASABAH,
            saldo = 0,
            totalKg = 0.0,
            noHp = data.noHp,
        )
        akunBaru.update { it + AkunDemo(user, password = "") }
        notifikasi?.tambah(
            uid = user.id,
            judul = "Selamat datang di SampahKita",
            isi = "Akunmu sudah aktif. Yuk buat tiket setor pertamamu!",
            tipe = TipeNotifikasi.INFO,
        )
        googleTanpaProfil.value = null
        userId.value = user.id
        return Result.success(user)
    }

    override suspend fun register(data: DataPendaftaran): Result<User> {
        delay(jedaMs)
        val username = data.username.lowercase()
        if (semuaAkun.any { it.user.email.equals(data.email, ignoreCase = true) }) {
            return Result.failure(AuthException("Email sudah terdaftar, silakan masuk"))
        }
        if (semuaAkun.any { it.terbaru().username == username }) {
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
            noHp = data.noHp,
        )
        akunBaru.update { it + AkunDemo(user, data.password) }
        notifikasi?.tambah(
            uid = user.id,
            judul = "Selamat datang di SampahKita",
            isi = "Akunmu sudah aktif. Yuk buat tiket setor pertamamu!",
            tipe = TipeNotifikasi.INFO,
        )
        userId.value = user.id
        return Result.success(user)
    }

    override suspend fun cekUsernameTersedia(username: String): Result<Boolean> {
        delay(jedaMs / 4)
        return Result.success(semuaAkun.none { it.terbaru().username == username.lowercase() })
    }

    /** Data user terbaru (username bisa sudah diganti lewat Edit Profil). */
    private suspend fun AkunDemo.terbaru(): User = userRepository.getUser(user.id) ?: user

    override fun akunPunyaPassword(): Boolean =
        semuaAkun.firstOrNull { it.user.id == userId.value }?.passwordSaatIni?.isNotEmpty() ?: true

    override suspend fun ubahPassword(passwordLama: String, passwordBaru: String): Result<Unit> {
        delay(jedaMs)
        val akun = semuaAkun.firstOrNull { it.user.id == userId.value }
            ?: return Result.failure(AuthException("Sesi berakhir, silakan keluar lalu masuk lagi"))
        if (akun.passwordSaatIni.isEmpty()) {
            return Result.failure(AuthException("Akun ini masuk dengan Google. Password dikelola oleh Google."))
        }
        if (akun.passwordSaatIni != passwordLama) return Result.failure(AuthException(PESAN_PASSWORD_LAMA_SALAH))
        passwordDiganti.update { it + (akun.user.id to passwordBaru) }
        notifikasi?.tambah(akun.user.id, "Password diubah", ISI_NOTIF_PASSWORD_DIUBAH, TipeNotifikasi.INFO)
        return Result.success(Unit)
    }

    /** Tidak ada email sungguhan; selalu "terkirim" seperti versi Firebase. */
    override suspend fun kirimLinkResetPassword(identifier: String): Result<Unit> {
        delay(jedaMs)
        return Result.success(Unit)
    }

    override suspend fun logout() {
        userId.value = null
        googleTanpaProfil.value = null
    }

    // Akun Google contoh untuk mencoba alur akun baru tanpa Firebase.
    companion object {
        /** Akun Google palsu untuk mencoba alur Lengkapi Profil dengan USE_FAKE_DATA. */
        const val EMAIL_GOOGLE = "pengguna.google@gmail.com"
        const val NAMA_GOOGLE = "Pengguna Google"
        const val UID_GOOGLE = "u-google-1"
    }
}
