package com.sampahkita.app.data.auth

import android.app.Activity
import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow

// Daftar kemampuan akun: login, daftar, login Google, ubah/lupa password, logout. Isinya ada di
// FirebaseAuthRepository (asli) dan FakeAuthRepository (data palsu).
interface AuthRepository {
    /**
     * Status sesi real-time. Emisi pertama baru dikirim setelah status diketahui
     * (splash menunggu ini), lalu setiap kali login/logout atau profil berubah.
     */
    val statusSesi: Flow<StatusSesi>

    /**
     * User yang sudah masuk penuh, atau null (belum masuk / masih harus melengkapi profil).
     * Turunan [statusSesi]: [StatusSesi.Masuk] → user, selain itu null.
     */
    val currentUser: Flow<User?>

    /** @param identifier username atau email. */
    suspend fun login(identifier: String, password: String): Result<User>

    /**
     * Masuk/daftar dengan akun Google (Credential Manager → Firebase Auth). Dipakai tombol
     * "Masuk dengan Google" dan "Daftar dengan Google".
     *
     * Gagal → [AuthException] berpesan siap tampil, atau [LoginGoogleDibatalkan] jika pengguna
     * menutup pilihan akun (jangan tampilkan apa pun).
     */
    suspend fun masukDenganGoogle(activity: Activity): Result<HasilGoogle>

    /**
     * Buat profil nasabah untuk akun Google yang baru masuk ([StatusSesi.PerluLengkapiProfil]).
     * Email diambil dari akun Google. Berhasil → status menjadi [StatusSesi.Masuk].
     */
    suspend fun lengkapiProfil(data: DataLengkapiProfil): Result<User>

    /**
     * Buat akun baru, selalu sebagai NASABAH (petugas dibuat lewat Console).
     * Berhasil → sudah dalam keadaan login.
     */
    suspend fun register(data: DataPendaftaran): Result<User>

    /** true jika username belum dipakai. Gagal (mis. offline) → Result.failure. */
    suspend fun cekUsernameTersedia(username: String): Result<Boolean>

    /**
     * false jika akun yang sedang masuk hanya bisa masuk lewat Google (tidak punya password),
     * sehingga password tidak bisa diubah di aplikasi.
     */
    fun akunPunyaPassword(): Boolean

    /**
     * Ganti password akun yang sedang login. Password lama diverifikasi ulang (reautentikasi)
     * lebih dulu; salah → Result.failure dengan pesan [PESAN_PASSWORD_LAMA_SALAH].
     * Berhasil → user mendapat notifikasi INFO.
     */
    suspend fun ubahPassword(passwordLama: String, passwordBaru: String): Result<Unit>

    /**
     * Kirim email link reset password (berbahasa Indonesia).
     * @param identifier email, atau username yang dicari emailnya di `usernames/{username}`.
     * Akun tidak terdaftar tetap dianggap berhasil, agar tidak membocorkan email/username mana
     * yang terdaftar. Failure hanya untuk masalah jaringan/batas percobaan.
     */
    suspend fun kirimLinkResetPassword(identifier: String): Result<Unit>

    /** Keluar, dan lupakan akun Google terpilih agar lain kali bisa memilih akun lain. */
    suspend fun logout()
}

/** Status sesi di HP ini. */
sealed interface StatusSesi {
    // Belum login: tampilkan halaman Login.
    data object BelumMasuk : StatusSesi

    /**
     * Sudah masuk dengan Google, tapi dokumen `users/{uid}` belum ada. Pengguna belum dianggap
     * masuk penuh sampai profil disimpan lewat [AuthRepository.lengkapiProfil].
     */
    data class PerluLengkapiProfil(val uid: String, val email: String, val namaGoogle: String?) : StatusSesi

    // Sudah login: [user] berisi profil dan perannya (nasabah/petugas).
    data class Masuk(val user: User) : StatusSesi
}

/** Hasil [AuthRepository.masukDenganGoogle]. */
sealed interface HasilGoogle {
    /** Profil sudah ada (termasuk email yang dulu daftar dengan password) → langsung ke beranda. */
    data class SudahPunyaProfil(val user: User) : HasilGoogle

    /** Akun Google baru → halaman Lengkapi Profil. */
    data class PerluLengkapiProfil(val email: String, val namaGoogle: String?) : HasilGoogle
}

/** Isi form pendaftaran yang sudah divalidasi dan dinormalisasi. */
data class DataPendaftaran(
    val nama: String,
    /** Huruf kecil. */
    val username: String,
    val email: String,
    /** Tanpa spasi/tanda hubung, mis. "081234567890" atau "+6281234567890". */
    val noHp: String,
    val password: String,
)

/** Isi form Lengkapi Profil (akun Google) yang sudah divalidasi dan dinormalisasi. */
data class DataLengkapiProfil(
    val nama: String,
    /** Huruf kecil. */
    val username: String,
    /** Tanpa spasi/tanda hubung. */
    val noHp: String,
)

/** Error autentikasi dengan pesan siap tampil ke pengguna. */
class AuthException(message: String) : Exception(message)

/** Pengguna menutup pilihan akun Google; bukan error, tidak perlu ditampilkan. */
class LoginGoogleDibatalkan : Exception("Login Google dibatalkan")

const val PESAN_USERNAME_DIPAKAI = "Username sudah dipakai"

const val PESAN_PASSWORD_LAMA_SALAH = "Password lama salah"

const val PESAN_GOOGLE_GAGAL = "Login Google gagal, coba lagi."

const val PESAN_TIDAK_ADA_AKUN_GOOGLE =
    "Tidak ada akun Google di perangkat ini. Tambahkan akun Google di Setelan HP."

/** Isi notifikasi setelah password berhasil diubah. */
const val ISI_NOTIF_PASSWORD_DIUBAH =
    "Password akunmu baru saja diubah. Jika ini bukan kamu, segera reset password."
