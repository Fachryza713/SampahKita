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
import com.sampahkita.app.data.koneksi.PemantauKoneksi
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.fake.FakeBankSampahRepository
import com.sampahkita.app.data.fake.FakeKategoriRepository
import com.sampahkita.app.data.fake.FakeNotifikasiRepository
import com.sampahkita.app.data.fake.FakeTiketRepository
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.fake.FakeUserRepository
import com.sampahkita.app.data.foto.PengolahFoto
import com.sampahkita.app.data.foto.PengolahFotoProfil
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.preferences.NotifikasiPreferences
import com.sampahkita.app.data.preferences.ThemePreferences
import com.sampahkita.app.data.remote.FirebaseAuthRepository
import com.sampahkita.app.data.remote.FirestoreBankSampahRepository
import com.sampahkita.app.data.remote.FirestoreKategoriRepository
import com.sampahkita.app.data.remote.FirestoreNotifikasiRepository
import com.sampahkita.app.data.remote.FirestorePencairanRepository
import com.sampahkita.app.data.remote.FirestoreTiketRepository
import com.sampahkita.app.data.remote.FirestoreTransaksiRepository
import com.sampahkita.app.data.remote.FirestoreUserRepository
import com.sampahkita.app.data.remote.seedIfEmpty
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.NotifikasiRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.data.rute.OsrmRuteRepository
import com.sampahkita.app.data.rute.RuteRepository
import com.sampahkita.app.notifikasi.PemantauNotifikasi
import com.sampahkita.app.ui.components.PemuatFotoProfil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * true = semua repository memakai data palsu ([com.sampahkita.app.data.dummy.DummyData]) di memori,
 * termasuk login dengan akun demo `nasabah` / `petugas` (123456).
 *
 * false = Firebase Auth + Cloud Firestore untuk semua data (fitur 15).
 * Selama google-services.json belum ada, data palsu tetap dipakai apa pun nilai flag ini.
 */
const val USE_FAKE_DATA = false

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
    val notifikasiPreferences = NotifikasiPreferences(appContext)

    /** Umur = umur aplikasi; dipakai untuk membagikan listener Firebase (auth, kategori, Bank Sampah) ke semua layar. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Online/offline HP: banner offline dan penguncian aksi yang mengubah saldo. */
    val statusKoneksi: StatusKoneksi = PemantauKoneksi(appContext, appScope)

    /** Lokasi HP untuk menghitung jarak ke Bank Sampah (jika izin diberikan). */
    val lokasiProvider = LokasiProvider(appContext)

    /** Rute di peta (OSRM FOSSGIS, gratis). Dipakai juga di mode data palsu karena bukan data SampahKita. */
    val ruteRepository: RuteRepository = OsrmRuteRepository()

    /** Satu set repository palsu yang saling terhubung; null jika memakai Firebase. */
    private val palsu: DataPalsu? = if (pakaiDataPalsu) DataPalsu(lokasiProvider) else null

    val userRepository: UserRepository = palsu?.users ?: FirestoreUserRepository(firestore)
    val authRepository: AuthRepository = palsu?.auth ?: FirebaseAuthRepository(appContext, firebaseAuth, firestore, appScope)
    val kategoriRepository: KategoriRepository =
        palsu?.kategori ?: FirestoreKategoriRepository(firestore, appScope, uidSaatIni = { firebaseAuth.currentUser?.uid })
    val bankSampahRepository: BankSampahRepository =
        palsu?.bankSampah ?: FirestoreBankSampahRepository(firestore, lokasiProvider, appScope)
    val transaksiRepository: TransaksiRepository = palsu?.transaksi ?: FirestoreTransaksiRepository(firestore)
    val pencairanRepository: PencairanRepository = palsu?.transaksi ?: FirestorePencairanRepository(firestore)
    val tiketRepository: TiketRepository = palsu?.tiket ?: FirestoreTiketRepository(firestore)
    val notifikasiRepository: NotifikasiRepository = palsu?.notifikasi ?: FirestoreNotifikasiRepository(firestore)

    /** Foto profil: kompres di HP (Edit Profil) dan cache bitmap bersama untuk semua avatar. */
    val pengolahFoto: PengolahFoto = PengolahFotoProfil(appContext)
    val pemuatFotoProfil = PemuatFotoProfil(userRepository)

    /** Pop-up notifikasi sistem + token FCM; dimulai di [SampahKitaApp.onCreate]. */
    val pemantauNotifikasi = PemantauNotifikasi(
        context = appContext,
        authRepository = authRepository,
        notifikasiRepository = notifikasiRepository,
        userRepository = userRepository,
        pakaiFcm = !pakaiDataPalsu,
        scope = appScope,
    )

    /**
     * Tulis kategori dan Bank Sampah awal ke Firestore (tombol debug "Isi Data Awal" di Profil petugas).
     * @return true jika data ditulis, false jika koleksi kategori sudah berisi.
     */
    suspend fun isiDataAwal(): Boolean {
        if (!firebaseTersedia) {
            throw OperasiGagalException("Firebase belum dikonfigurasi. Tambahkan app/google-services.json lalu build ulang.")
        }
        return seedIfEmpty(firestore, firebaseAuth.currentUser?.uid)
    }
}

/** Ambil [AppContainer] di dalam `viewModelFactory { initializer { ... } }`. */
fun CreationExtras.appContainer(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SampahKitaApp).container

/** Repository palsu yang berbagi data: setoran/pencairan mengubah saldo user yang sama. */
private class DataPalsu(lokasiProvider: LokasiProvider) {
    val users = FakeUserRepository()
    val notifikasi = FakeNotifikasiRepository()
    val auth = FakeAuthRepository(users, notifikasi = notifikasi)
    val kategori = FakeKategoriRepository()
    val bankSampah = FakeBankSampahRepository(lokasiProvider.lokasi)
    val transaksi = FakeTransaksiRepository(users, notifikasi = notifikasi)
    val tiket = FakeTiketRepository(users, transaksi, kategori)
}
