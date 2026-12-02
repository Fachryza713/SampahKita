package com.sampahkita.app.data.remote

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.toObject
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.auth.AuthRepository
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
