package com.sampahkita.app.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.sampahkita.app.SampahKitaApp
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.fake.FakeAuthRepository
import com.sampahkita.app.data.fake.FakeBankSampahRepository
import com.sampahkita.app.data.fake.FakeKategoriRepository
import com.sampahkita.app.data.fake.FakeTiketRepository
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.preferences.SessionPreferences
import com.sampahkita.app.data.preferences.ThemePreferences
import com.sampahkita.app.data.remote.seedIfEmpty
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.data.repository.UserRepository

/**
 * true = semua repository memakai data palsu ([com.sampahkita.app.data.dummy.DummyData]) di memori.
 *
 * Implementasi Firestore menyusul: AuthRepository di fitur 13, repository lain di fitur 15.
 * Ubah ke false setelah itu. Selama google-services.json belum ada, data palsu tetap dipakai.
 */
const val USE_FAKE_DATA = true

/**
 * DI manual: membuat Firebase dan semua repository satu kali untuk seluruh aplikasi.
 * ViewModel mengambil repository dari sini lewat `ViewModelProvider.Factory` (lihat [appContainer]).
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** true jika google-services.json terpasang sehingga FirebaseApp terinisialisasi. */
    val firebaseTersedia: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    /** Repository palsu dipakai jika diminta lewat [USE_FAKE_DATA] atau Firebase belum dikonfigurasi. */
    val pakaiDataPalsu: Boolean = USE_FAKE_DATA || !firebaseTersedia

    /** Hanya boleh diakses jika [firebaseTersedia]. */
    val firebaseAuth: FirebaseAuth by lazy { Firebase.auth }

    /** Hanya boleh diakses jika [firebaseTersedia]. Pengaturan cache lokal diatur di [SampahKitaApp]. */
    val firestore: FirebaseFirestore by lazy { Firebase.firestore }

    val themePreferences = ThemePreferences(appContext)

    // Fitur 13: jika !pakaiDataPalsu → FirebaseAuthRepository(firebaseAuth, firestore).
    // Fitur 15: jika !pakaiDataPalsu → implementasi Firestore untuk repository di bawah ini.
    val userRepository: UserRepository = FakeUserRepository()
    val authRepository: AuthRepository = FakeAuthRepository(SessionPreferences(appContext), userRepository)
    val kategoriRepository: KategoriRepository = FakeKategoriRepository()
    val bankSampahRepository: BankSampahRepository = FakeBankSampahRepository()
    val transaksiRepository: TransaksiRepository = FakeTransaksiRepository()
    val tiketRepository: TiketRepository = FakeTiketRepository()

    /**
     * Tulis kategori dan Bank Sampah awal ke Firestore (tombol debug "Isi Data Awal" di Profil petugas).
     * @return true jika data ditulis, false jika koleksi kategori sudah berisi.
     */
    suspend fun isiDataAwal(): Boolean {
        check(firebaseTersedia) { "Firebase belum dikonfigurasi. Tambahkan app/google-services.json lalu build ulang." }
        return seedIfEmpty(firestore, firebaseAuth.currentUser?.uid)
    }
}

/** Ambil [AppContainer] di dalam `viewModelFactory { initializer { ... } }`. */
fun CreationExtras.appContainer(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SampahKitaApp).container
