package com.sampahkita.app.data.remote

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.toObject
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataLengkapiProfil
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.ISI_NOTIF_PASSWORD_DIUBAH
import com.sampahkita.app.data.auth.LoginGoogleDibatalkan
import com.sampahkita.app.data.auth.PESAN_GOOGLE_GAGAL
import com.sampahkita.app.data.auth.PESAN_PASSWORD_LAMA_SALAH
import com.sampahkita.app.data.auth.PESAN_TIDAK_ADA_AKUN_GOOGLE
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.remote.dto.NotifikasiDto
import com.sampahkita.app.data.remote.dto.UserDto
import com.sampahkita.app.data.remote.dto.UsernameDto
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await

const val PESAN_KREDENSIAL_SALAH = "Username/email atau password salah"

/*
 * Pesan khusus kode Firebase Auth yang artinya bergantung konteks (login/daftar/ubah password).
 * null = bukan kode khusus; exception diteruskan apa adanya dan dipetakan `toPesanIndonesia()`
 * di ViewModel (jaringan, terlalu banyak percobaan, Firestore, dll.).
 */

/** Pesan khusus saat login. */
fun pesanErrorAuth(e: Throwable): String? = when {
    e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" -> "Akun ini dinonaktifkan"
    // Termasuk email tidak terdaftar & password salah (dengan email enumeration protection
    // keduanya sama-sama INVALID_LOGIN_CREDENTIALS) — jangan bocorkan mana yang salah.
    e is FirebaseAuthInvalidUserException || e is FirebaseAuthInvalidCredentialsException -> PESAN_KREDENSIAL_SALAH
    e is AuthException -> e.message ?: PESAN_KREDENSIAL_SALAH
    else -> null
}

/** Pesan khusus saat mendaftar / mengecek username. */
fun pesanErrorDaftar(e: Throwable): String? = when {
    e is FirebaseAuthUserCollisionException -> "Email sudah terdaftar, silakan masuk"
    e is FirebaseAuthWeakPasswordException -> "Password terlalu lemah"
    e is FirebaseAuthInvalidCredentialsException -> "Format email tidak valid"
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ->
        PESAN_USERNAME_DIPAKAI
    e is AuthException -> e.message ?: "Gagal mendaftar, coba lagi"
    else -> null
}

/** Pesan khusus saat mengubah password. */
fun pesanErrorUbahPassword(e: Throwable): String? = when {
    // Subkelas FirebaseAuthInvalidCredentialsException: harus dicek lebih dulu.
    e is FirebaseAuthWeakPasswordException -> "Password baru terlalu lemah"
    e is FirebaseAuthInvalidCredentialsException -> PESAN_PASSWORD_LAMA_SALAH
    e is FirebaseAuthInvalidUserException || e is FirebaseAuthRecentLoginRequiredException ->
        "Sesi berakhir, silakan keluar lalu masuk lagi"
    e is AuthException -> e.message ?: "Gagal mengubah password, coba lagi"
    else -> null
}

/** Pesan khusus saat masuk ke Firebase dengan token Google. */
fun pesanErrorGoogle(e: Throwable): String? = when {
    e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" -> "Akun ini dinonaktifkan"
    // Token ditolak, provider Google belum diaktifkan di Console, dll.
    e is FirebaseAuthException -> PESAN_GOOGLE_GAGAL
    e is AuthException -> e.message ?: PESAN_GOOGLE_GAGAL
    else -> null
}

/** Kode Auth yang dikenali → [AuthException] berpesan khusus; selain itu exception asli diteruskan. */
private fun gagal(e: Throwable, pesanKhusus: (Throwable) -> String?): Result<Nothing> =
    Result.failure(pesanKhusus(e)?.let(::AuthException) ?: e)

/** Username yang boleh dicari di `usernames/{username}` (juga mencegah path Firestore tidak valid). */
private val POLA_USERNAME = Regex("[a-z0-9._]{1,30}")

/**
 * Login dengan Firebase Auth. Sesi disimpan oleh Firebase Auth sendiri (tetap login
 * setelah aplikasi ditutup); profil & role dibaca dari `users/{uid}`.
 *
 * @param scope untuk membagikan satu listener [statusSesi] ke semua ViewModel.
 */
class FirebaseAuthRepository(
    context: Context,
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    scope: CoroutineScope,
) : AuthRepository {

    private val appContext = context.applicationContext

    /** Pemilih akun Google dan penghapus akun terpilih saat logout. */
    private val credentialManager by lazy { CredentialManager.create(appContext) }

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
    override val statusSesi: Flow<StatusSesi> = uid
        .flatMapLatest { id -> if (id == null) flowOf(StatusSesi.BelumMasuk) else statusDokumen(id) }
        .distinctUntilChanged()
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    override val currentUser: Flow<User?> = statusSesi
        .map { (it as? StatusSesi.Masuk)?.user }
        .distinctUntilChanged()

    /**
     * MetadataChanges.INCLUDE: dokumen yang tidak ada di cache belum tentu tidak ada di server
     * (mis. baru login di HP ini). Untuk akun Google, "belum punya profil" baru disimpulkan dari
     * jawaban server, supaya halaman Lengkapi Profil tidak muncul sekilas untuk akun yang
     * profilnya sudah ada.
     */
    private fun statusDokumen(uid: String): Flow<StatusSesi> = callbackFlow {
        val registration = db.collection(FirestorePaths.USERS).document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> {
                        Log.w(TAG, "Gagal membaca users/$uid", error)
                        trySend(StatusSesi.BelumMasuk)
                    }
                    snapshot == null -> Unit
                    snapshot.exists() -> snapshot.toObject<UserDto>()?.toDomain()?.let { trySend(StatusSesi.Masuk(it)) }
                    else -> {
                        val status = statusTanpaProfil(uid)
                        // Akun Google: tunggu server. Akun email: langsung, seperti sebelumnya.
                        if (status !is StatusSesi.PerluLengkapiProfil || !snapshot.metadata.isFromCache) {
                            trySend(status)
                        }
                    }
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Masuk di Auth tapi `users/{uid}` tidak ada. Hanya akun Google yang diarahkan ke Lengkapi
     * Profil. Akun email/password tanpa profil (sesaat selama [register], atau profil gagal
     * dibuat) dianggap belum masuk, sama seperti sebelum ada login Google.
     */
    private fun statusTanpaProfil(uid: String): StatusSesi {
        val akun = auth.currentUser?.takeIf { it.uid == uid } ?: return StatusSesi.BelumMasuk
        val akunGoogle = akun.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        return if (akunGoogle) {
            StatusSesi.PerluLengkapiProfil(uid = uid, email = akun.email.orEmpty(), namaGoogle = akun.displayName)
        } else {
            StatusSesi.BelumMasuk
        }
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
            gagal(e, ::pesanErrorAuth)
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
            return gagal(e, ::pesanErrorDaftar)
        }

        return try {
            // 2. Satu transaksi: klaim username + profil + notifikasi selamat datang.
            val user = buatProfilNasabah(
                uid = akun.uid,
                email = data.email,
                nama = data.nama,
                username = username,
                noHp = data.noHp,
            )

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
            gagal(e, ::pesanErrorDaftar)
        }
    }

    override suspend fun lengkapiProfil(data: DataLengkapiProfil): Result<User> {
        val akun = auth.currentUser
            ?: return Result.failure(AuthException("Sesi berakhir, silakan masuk lagi"))
        val email = akun.email
            ?: return Result.failure(AuthException("Akun Google ini tidak punya email. Pakai akun lain."))
        // Tanpa email verifikasi: email akun Google sudah terverifikasi.
        // Gagal → akun Auth dibiarkan; pengguna bisa mencoba lagi atau memilih akun lain.
        return try {
            Result.success(
                buatProfilNasabah(
                    uid = akun.uid,
                    email = email,
                    nama = data.nama,
                    username = data.username.lowercase(),
                    noHp = data.noHp,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Lengkapi profil gagal", e)
            gagal(e, ::pesanErrorDaftar)
        }
    }

    /**
     * Satu transaksi untuk akun baru (daftar email maupun Google): klaim `usernames/{username}`,
     * buat `users/{uid}` sebagai NASABAH bersaldo 0, dan notifikasi selamat datang.
     *
     * Jika `users/{uid}` ternyata sudah ada (mis. simpan terkirim dua kali), profil itu yang
     * dikembalikan tanpa menulis apa pun, sehingga tidak pernah ada profil ganda.
     *
     * @throws FirebaseFirestoreException ALREADY_EXISTS jika username sudah dipakai.
     */
    private suspend fun buatProfilNasabah(
        uid: String,
        email: String,
        nama: String,
        username: String,
        noHp: String,
    ): User {
        val user = User(
            id = uid,
            nama = nama,
            username = username,
            email = email,
            role = Role.NASABAH,
            saldo = 0,
            totalKg = 0.0,
            noHp = noHp,
        )
        val userRef = db.collection(FirestorePaths.USERS).document(uid)
        val usernameRef = db.collection(FirestorePaths.USERNAMES).document(username)
        return db.runTransaction { tx ->
            tx.get(userRef).toObject<UserDto>()?.toDomain()?.let { return@runTransaction it }
            if (tx.get(usernameRef).exists()) {
                // Direbut orang lain sejak dicek di form.
                throw FirebaseFirestoreException(PESAN_USERNAME_DIPAKAI, FirebaseFirestoreException.Code.ALREADY_EXISTS)
            }
            tx.set(usernameRef, UsernameDto(uid = uid, email = email))
            tx.set(userRef, user.toDto())
            tx.set(
                db.collection(FirestorePaths.notifikasi(uid)).document(),
                NotifikasiDto(
                    judul = "Selamat datang di SampahKita",
                    isi = "Akunmu sudah aktif. Yuk buat tiket setor pertamamu!",
                    tipe = "INFO",
                ),
            )
            user
        }.await()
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
            gagal(e, ::pesanErrorDaftar)
        }
    }

    override fun akunPunyaPassword(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } ?: true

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
            return gagal(e, ::pesanErrorUbahPassword)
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
                e is FirebaseAuthInvalidCredentialsException -> Result.failure(AuthException("Format email tidak valid"))
                // Jaringan, terlalu banyak percobaan, dll.: dipetakan toPesanIndonesia() di ViewModel.
                else -> Result.failure(e)
            }
        }
    }

    override suspend fun masukDenganGoogle(activity: Activity): Result<HasilGoogle> {
        val clientId = webClientId() ?: run {
            Log.w(TAG, "default_web_client_id tidak ada: aktifkan provider Google lalu unduh ulang google-services.json")
            return Result.failure(AuthException(PESAN_GOOGLE_GAGAL))
        }

        // 1. Bottom sheet "Sign in with Google": pilih akun (atau tambah akun) → ID token.
        val idToken = try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
                .build()
            idTokenDari(credentialManager.getCredential(activity, request).credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            return Result.failure(LoginGoogleDibatalkan())
        } catch (e: NoCredentialException) {
            Log.w(TAG, "Tidak ada akun Google (atau SHA-1/client ID belum didaftarkan)", e)
            return Result.failure(AuthException(PESAN_TIDAK_ADA_AKUN_GOOGLE))
        } catch (e: GetCredentialException) {
            // Termasuk developer error: biasanya SHA-1 laptop/keystore belum didaftarkan atau client ID salah.
            Log.w(TAG, "Credential Manager gagal (${e.type}): ${e.errorMessage}", e)
            return Result.failure(AuthException(PESAN_GOOGLE_GAGAL))
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Token Google tidak valid", e)
            return Result.failure(AuthException(PESAN_GOOGLE_GAGAL))
        } ?: return Result.failure(AuthException(PESAN_GOOGLE_GAGAL))

        // 2. Masuk ke Firebase. Satu akun per email: email yang dulu daftar dengan password
        //    masuk ke uid yang sama, sehingga profilnya langsung ditemukan.
        return try {
            val akun = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user
                ?: return Result.failure(AuthException(PESAN_GOOGLE_GAGAL))
            val user = db.collection(FirestorePaths.USERS).document(akun.uid).get().await()
                .toObject<UserDto>()?.toDomain()
            Result.success(
                if (user != null) {
                    HasilGoogle.SudahPunyaProfil(user)
                } else {
                    HasilGoogle.PerluLengkapiProfil(email = akun.email.orEmpty(), namaGoogle = akun.displayName)
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Masuk Firebase dengan Google gagal", e)
            gagal(e, ::pesanErrorGoogle)
        }
    }

    // Ambil token Google dari akun yang dipilih; token ini ditukar dengan sesi Firebase.
    private fun idTokenDari(credential: Credential): String? {
        val tipeGoogle = credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
        if (credential !is CustomCredential || !tipeGoogle) {
            Log.w(TAG, "Kredensial bukan Google ID token: ${credential.type}")
            return null
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /**
     * Web client ID OAuth dari `R.string.default_web_client_id`, yang dibuat plugin
     * google-services dari google-services.json setelah provider Google diaktifkan.
     * Dicari lewat nama (bukan `R.string...` langsung) supaya proyek tetap bisa di-build tanpa
     * google-services.json atau dengan file lama yang belum berisi oauth_client.
     * Resource ini dijaga dari resource shrinker oleh res/raw/keep.xml.
     */
    @SuppressLint("DiscouragedApi")
    private fun webClientId(): String? {
        val id = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        return if (id == 0) null else appContext.getString(id).takeIf { it.isNotBlank() }
    }

    override suspend fun logout() {
        auth.signOut()
        // Lupakan akun Google terpilih, agar login Google berikutnya menampilkan pilihan akun lagi.
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Mis. HP tanpa Google Play Services; logout tetap berhasil.
            Log.w(TAG, "clearCredentialState gagal", e)
        }
    }

    // Label Logcat untuk file ini.
    private companion object {
        const val TAG = "FirebaseAuthRepo"
    }
}
