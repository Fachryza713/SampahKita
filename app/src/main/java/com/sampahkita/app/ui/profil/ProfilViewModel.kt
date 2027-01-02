package com.sampahkita.app.ui.profil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.BuildConfig
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Nama anggota kelompok untuk dialog "Tentang SampahKita". */
val ANGGOTA_KELOMPOK = listOf(
    "Favian Nazmi — 24523059",
    "Fachryza Manggalih Enno Dellavito — 24523074",
    "Azzikri Assidqi Samani — 24523080",
    "Zatya Nurmalia Septyanda — 24523180",
)

/** "Rina Lestari" → "RL", "Budi" → "B". */
fun inisial(nama: String): String =
    nama.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }

// Logika Profil: data pengguna, keluar akun, dan isi data awal (khusus pengembang).
class ProfilViewModel(
    private val authRepository: AuthRepository,
    /** Tulis data awal ke Firestore; true jika ditulis, false jika sudah ada. */
    private val isiDataAwal: suspend () -> Boolean,
    /** Mis. "1.0". */
    val versiAplikasi: String,
) : ViewModel() {

    // Profil pengguna yang login (real-time).
    val user: StateFlow<User?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Benar selama data awal sedang ditulis; tombolnya dimatikan.
    private val _sedangMengisiData = MutableStateFlow(false)
    val sedangMengisiData: StateFlow<Boolean> = _sedangMengisiData.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Mencegah logout terpanggil dua kali karena ketukan ganda. */
    private var sedangKeluar = false

    // Keluar dari akun, lalu [selesai] memindahkan layar ke Login.
    fun logout(selesai: () -> Unit) {
        if (sedangKeluar) return
        sedangKeluar = true
        viewModelScope.launch {
            authRepository.logout()
            selesai()
        }
    }

    /** Tombol debug "Isi Data Awal" (hanya petugas, build debug). */
    fun mulaiIsiDataAwal() {
        if (_sedangMengisiData.value) return
        _sedangMengisiData.value = true
        viewModelScope.launch {
            val pesan = try {
                if (isiDataAwal()) {
                    "Data awal berhasil ditulis ke Firestore."
                } else {
                    "Data awal sudah ada, tidak ada yang ditulis."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Gagal mengisi data awal: ${e.toPesanIndonesia()}"
            } finally {
                _sedangMengisiData.value = false
            }
            _pesan.send(pesan)
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ProfilViewModel(
                    authRepository = c.authRepository,
                    isiDataAwal = c::isiDataAwal,
                    versiAplikasi = BuildConfig.VERSION_NAME,
                )
            }
        }
    }
}
