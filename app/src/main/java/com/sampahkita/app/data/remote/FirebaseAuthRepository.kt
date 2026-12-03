package com.sampahkita.app.data.remote

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.toObject
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.ISI_NOTIF_PASSWORD_DIUBAH
import com.sampahkita.app.data.auth.PESAN_PASSWORD_LAMA_SALAH
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

const val PESAN_KREDENSIAL_SALAH = "Username/email atau password salah"

/** Petakan exception Firebase ke pesan ramah berbahasa Indonesia. */
fun pesanErrorAuth(e: Throwable): String = when {
    e is FirebaseNetworkException -> "Tidak ada koneksi internet"
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Tidak ada koneksi internet"
    e is FirebaseTooManyRequestsException -> "Terlalu banyak percobaan, coba lagi beberapa menit lagi"
    e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" -> "Akun ini dinonaktifkan"
    // Termasuk email tidak terdaftar & password salah (dengan email enumeration protection
    // keduanya sama-sama INVALID_LOGIN_CREDENTIALS) — jangan bocorkan mana yang salah.
    e is FirebaseAuthInvalidUserException || e is FirebaseAuthInvalidCredentialsException -> PESAN_KREDENSIAL_SALAH
    e is AuthException -> e.message ?: PESAN_KREDENSIAL_SALAH
    else -> "Gagal masuk, coba lagi"
}

/** Petakan exception saat mendaftar ke pesan ramah berbahasa Indonesia. */
fun pesanErrorDaftar(e: Throwable): String = when {
    e is FirebaseAuthUserCollisionException -> "Email sudah terdaftar, silakan masuk"
    e is FirebaseAuthWeakPasswordException -> "Password terlalu lemah"
    e is FirebaseAuthInvalidCredentialsException -> "Format email tidak valid"
    e is FirebaseNetworkException -> "Tidak ada koneksi internet"
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Tidak ada koneksi internet"
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ->
        PESAN_USERNAME_DIPAKAI
    e is FirebaseTooManyRequestsException -> "Terlalu banyak percobaan, coba lagi beberapa menit lagi"
    e is AuthException -> e.message ?: "Gagal mendaftar, coba lagi"
    else -> "Gagal mendaftar, coba lagi"
}

/** Petakan exception saat mengubah password ke pesan ramah berbahasa Indonesia. */
fun pesanErrorUbahPassword(e: Throwable): String = when {
    e is FirebaseNetworkException -> "Tidak ada koneksi internet"
    e is FirebaseTooManyRequestsException -> "Terlalu banyak percobaan, coba lagi beberapa menit lagi"
    // Subkelas FirebaseAuthInvalidCredentialsException: harus dicek lebih dulu.
    e is FirebaseAuthWeakPasswordException -> "Password baru terlalu lemah"
    e is FirebaseAuthInvalidCredentialsException -> PESAN_PASSWORD_LAMA_SALAH
    e is FirebaseAuthInvalidUserException || e is FirebaseAuthRecentLoginRequiredException ->
        "Sesi berakhir, silakan keluar lalu masuk lagi"
    e is AuthException -> e.message ?: "Gagal mengubah password, coba lagi"
    else -> "Gagal mengubah password, coba lagi"
}

/** Username yang boleh dicari di `usernames/{username}` (juga mencegah path Firestore tidak valid). */
private val POLA_USERNAME = Regex("[a-z0-9._]{1,30}")

/**
 * Login dengan Firebase Auth. Sesi disimpan oleh Firebase Auth sendiri (tetap login
 * setelah aplikasi ditutup); profil & role dibaca dari `users/{uid}`.
 *
 * @param scope untuk membagikan satu listener [currentUser] ke semua ViewModel.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    scope: CoroutineScope,
) : AuthRepository {

    /** uid yang sedang login; berubah saat login/logout. Listener memanggil sekali di awal. */
    private val uid: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    /**
     * Gabungan auth state + snapshot listener `users/{uid}`, sehingga perubahan saldo/nama
     * langsung terlihat. Saat logout uid jadi null dan listener dokumen ikut dilepas.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override val currentUser: Flow<User?> = uid
        .flatMapLatest { id -> if (id == null) flowOf(null) else dokumenUser(id) }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    private fun dokumenUser(uid: String): Flow<User?> = callbackFlow {
        val registration = db.collection(FirestorePaths.USERS).document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Gagal membaca users/$uid", error)
                    trySend(null)
                } else {
                    trySend(snapshot?.toObject<UserDto>()?.toDomain())
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun login(identifier: String, password: String): Result<User> {
        return try {
            val email = emailDari(identifier.trim())
                ?: return Result.failure(AuthException(PESAN_KREDENSIAL_SALAH))
            val uid = auth.signInWithEmailAndPassword(email, password).await().user?.uid
                ?: return Result.failure(AuthException(PESAN_KREDENSIAL_SALAH))
            val user = db.collection(FirestorePaths.USERS).document(uid).get().await()
                .toObject<UserDto>()?.toDomain()
            if (user == null) {
                // Akun ada di Auth tapi dokumen users/{uid} belum dibuat.
                auth.signOut()
                Result.failure(AuthException("Data akun tidak ditemukan. Hubungi petugas Bank Sampah."))
            } else {
                Result.success(user)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Login gagal", e)
            Result.failure(AuthException(pesanErrorAuth(e)))
        }
    }

    /**
     * "@" → email apa adanya. Selain itu username: ubah ke huruf kecil lalu cari emailnya di
     * `usernames/{username}`. null jika tidak terdaftar.
     */
    private suspend fun emailDari(identifier: String): String? {
        if ('@' in identifier) return identifier
        val username = identifier.lowercase()
        if (!POLA_USERNAME.matches(username) || username == "." || username == "..") return null
        return db.collection(FirestorePaths.USERNAMES).document(username).get().await()
            .toObject<UsernameDto>()?.email?.takeIf { it.isNotBlank() }
    }

    override suspend fun register(data: DataPendaftaran): Result<User> {
        val username = data.username.lowercase()
        // 1. Akun Auth (langsung login).
        val akun = try {
            auth.createUserWithEmailAndPassword(data.email, data.password).await().user
                ?: return Result.failure(AuthException("Gagal mendaftar, coba lagi"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "createUser gagal", e)
            return Result.failure(AuthException(pesanErrorDaftar(e)))
        }

        val user = User(
            id = akun.uid,
            nama = data.nama,
            username = username,
            email = data.email,
            role = Role.NASABAH,
            saldo = 0,
            totalKg = 0.0,
            noHp = data.noHp,
        )
        return try {
            // 2. Satu transaksi: klaim username + profil + notifikasi selamat datang.
            db.runTransaction { tx ->
                val usernameRef = db.collection(FirestorePaths.USERNAMES).document(username)
                if (tx.get(usernameRef).exists()) {
                    // Direbut orang lain sejak dicek di form.
                    throw FirebaseFirestoreException(PESAN_USERNAME_DIPAKAI, FirebaseFirestoreException.Code.ALREADY_EXISTS)
                }
                tx.set(usernameRef, UsernameDto(uid = akun.uid, email = data.email))
                tx.set(db.collection(FirestorePaths.USERS).document(akun.uid), user.toDto())
                tx.set(
                    db.collection(FirestorePaths.notifikasi(akun.uid)).document(),
                    NotifikasiDto(
                        judul = "Selamat datang di SampahKita",
                        isi = "Akunmu sudah aktif. Yuk buat tiket setor pertamamu!",
                        tipe = "INFO",
                    ),
                )
            }.await()

            // 3. Email verifikasi (belum wajib); gagal kirim tidak membatalkan pendaftaran.
            try {
                auth.setLanguageCode("id")
                akun.sendEmailVerification().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Email verifikasi gagal dikirim", e)
            }
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Membuat profil gagal, akun Auth dihapus", e)
            // Langkah 2 gagal → jangan tinggalkan akun Auth tanpa profil.
            try {
                akun.delete().await()
            } catch (hapus: Exception) {
                Log.w(TAG, "Gagal menghapus akun Auth", hapus)
                auth.signOut()
            }
            Result.failure(AuthException(pesanErrorDaftar(e)))
        }
    }

    override suspend fun cekUsernameTersedia(username: String): Result<Boolean> {
        val u = username.lowercase()
        if (!POLA_USERNAME.matches(u) || u == "." || u == "..") return Result.success(false)
        return try {
            // Source.SERVER: jangan percaya cache untuk keputusan "tersedia".
            Result.success(!db.collection(FirestorePaths.USERNAMES).document(u).get(Source.SERVER).await().exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(AuthException(pesanErrorDaftar(e)))
        }
    }

    override suspend fun ubahPassword(passwordLama: String, passwordBaru: String): Result<Unit> {
        val akun = auth.currentUser
        val email = akun?.email
            ?: return Result.failure(AuthException("Sesi berakhir, silakan keluar lalu masuk lagi"))
        try {
            // 1. Reautentikasi: updatePassword ditolak jika login terakhir sudah lama.
            akun.reauthenticate(EmailAuthProvider.getCredential(email, passwordLama)).await()
            // 2. Ganti password; sesi di HP ini tetap login.
            akun.updatePassword(passwordBaru).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Ubah password gagal", e)
            return Result.failure(AuthException(pesanErrorUbahPassword(e)))
        }

        // 3. Notifikasi keamanan; gagal dibuat tidak membatalkan perubahan password.
        try {
            db.collection(FirestorePaths.notifikasi(akun.uid)).document().set(
                NotifikasiDto(
                    judul = "Password diubah",
                    isi = ISI_NOTIF_PASSWORD_DIUBAH,
                    tipe = TipeNotifikasi.INFO.name,
                ),
            ).tungguTulis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Notifikasi ubah password gagal dibuat", e)
        }
        return Result.success(Unit)
    }

    override suspend fun kirimLinkResetPassword(identifier: String): Result<Unit> {
        return try {
            val email = emailDari(identifier.trim())
            if (email == null) {
                // Username tidak terdaftar: pura-pura terkirim.
                Log.i(TAG, "Reset password: username tidak terdaftar")
            } else {
                auth.setLanguageCode("id")
                auth.sendPasswordResetEmail(email).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Kirim reset password gagal", e)
            when {
                // Email tidak terdaftar (jika email enumeration protection mati): jangan dibocorkan.
                e is FirebaseAuthInvalidUserException -> Result.success(Unit)
                e is FirebaseNetworkException ||
                    (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ->
                    Result.failure(AuthException("Tidak ada koneksi internet"))
                e is FirebaseTooManyRequestsException ->
                    Result.failure(AuthException("Terlalu banyak percobaan, coba lagi beberapa menit lagi"))
                e is FirebaseAuthInvalidCredentialsException -> Result.failure(AuthException("Format email tidak valid"))
                else -> Result.failure(AuthException("Gagal mengirim link reset, coba lagi"))
            }
        }
    }

    override suspend fun loginWithGoogle(): Result<User> =
        // TODO: Credential Manager + Firebase GoogleAuthProvider
        Result.failure(AuthException("Login Google segera hadir"))

    override suspend fun logout() {
        auth.signOut()
    }

    private companion object {
        const val TAG = "FirebaseAuthRepo"
    }
}
