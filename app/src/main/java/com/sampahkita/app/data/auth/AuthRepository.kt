package com.sampahkita.app.data.auth

import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /** User yang sedang login, atau null jika belum login. */
    val currentUser: Flow<User?>

    /** @param identifier username atau email. */
    suspend fun login(identifier: String, password: String): Result<User>

    suspend fun loginWithGoogle(): Result<User>

    /**
     * Buat akun baru, selalu sebagai NASABAH (petugas dibuat lewat Console).
     * Berhasil → sudah dalam keadaan login.
     */
    suspend fun register(data: DataPendaftaran): Result<User>

    /** true jika username belum dipakai. Gagal (mis. offline) → Result.failure. */
    suspend fun cekUsernameTersedia(username: String): Result<Boolean>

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

    suspend fun logout()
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

/** Error autentikasi dengan pesan siap tampil ke pengguna. */
class AuthException(message: String) : Exception(message)

const val PESAN_USERNAME_DIPAKAI = "Username sudah dipakai"

const val PESAN_PASSWORD_LAMA_SALAH = "Password lama salah"

/** Isi notifikasi setelah password berhasil diubah. */
const val ISI_NOTIF_PASSWORD_DIUBAH =
    "Password akunmu baru saja diubah. Jika ini bukan kamu, segera reset password."
