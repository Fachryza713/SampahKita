package com.sampahkita.app.ui.notifikasi

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BATAS_NOTIFIKASI
import com.sampahkita.app.data.repository.NotifikasiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.toPesanIndonesia
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Semua yang ditampilkan halaman Notifikasi.
@Immutable
data class NotifikasiUiState(
    val kelompok: List<KelompokNotifikasi> = emptyList(),
    val adaBelumDibaca: Boolean = false,
    /** "Tandai semua dibaca" sedang berjalan (tombol dinonaktifkan). */
    val sedangMenandai: Boolean = false,
    /** Acuan "5 menit lalu"; diperbarui tiap menit. */
    val sekarang: LocalDateTime = LocalDateTime.now(),
    /** true jika mungkin masih ada notifikasi lama yang belum dimuat. */
    val bisaMuatLagi: Boolean = false,
    /** Jumlah dokumen di halaman yang sudah dimuat (termasuk yang sedang disembunyikan). */
    val jumlahDimuat: Int = 0,
)

// Logika Notifikasi: muat daftar, tandai dibaca, serta hapus dengan tombol "Urungkan".
@OptIn(ExperimentalCoroutinesApi::class)
class NotifikasiViewModel(
    private val authRepository: AuthRepository,
    private val notifikasiRepository: NotifikasiRepository,
) : ViewModel() {

    private val muatUlang = MutableStateFlow(0)

    /** Sudah digeser untuk dihapus, menunggu Snackbar "Urungkan" selesai. */
    private val disembunyikan = MutableStateFlow<Set<String>>(emptySet())

    private val sedangMenandai = MutableStateFlow(false)

    /** Jumlah notifikasi yang dipantau; bertambah [BATAS_NOTIFIKASI] setiap "muat lagi". */
    private val batas = MutableStateFlow(BATAS_NOTIFIKASI)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    private val pengguna: StateFlow<User?> =
        authRepository.currentUser.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val jam: Flow<LocalDateTime> = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(60_000)
        }
    }

    /** Real-time: notifikasi baru langsung muncul di atas. */
    val uiState: StateFlow<UiState<NotifikasiUiState>> = muatUlang
        .flatMapLatest {
            combine(daftar(), disembunyikan, jam, sedangMenandai) { (list, n), sembunyi, sekarang, menandai ->
                val tampil = list.filterNot { it.id in sembunyi }
                NotifikasiUiState(
                    kelompok = kelompokkanNotifikasi(tampil, sekarang.toLocalDate()),
                    adaBelumDibaca = tampil.any { !it.dibaca },
                    sedangMenandai = menandai,
                    sekarang = sekarang,
                    bisaMuatLagi = list.size >= n,
                    jumlahDimuat = list.size,
                )
            }.asUiState(kosong = { it.kelompok.isEmpty() })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    /** Notifikasi halaman yang dimuat, beserta batas yang dipakai. */
    private fun daftar(): Flow<Pair<List<Notifikasi>, Int>> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList<Notifikasi>() to BATAS_NOTIFIKASI)
            } else {
                batas.flatMapLatest { n -> notifikasiRepository.notifikasi(uid, n).map { it to n } }
            }
        }

    /** Dipanggil saat daftar di-scroll mendekati akhir. */
    fun muatLagi() {
        val s = uiState.value.dataOrNull() ?: return
        // Hanya jika halaman terakhir penuh, agar tidak menambah batas berkali-kali sebelum data tiba.
        if (s.bisaMuatLagi && s.jumlahDimuat >= batas.value) batas.update { it + BATAS_NOTIFIKASI }
    }

    /** Tandai dibaca; kembalikan halaman terkait yang perlu dibuka (null = tidak ada). */
    fun buka(n: Notifikasi): TujuanNotifikasi? {
        val user = pengguna.value ?: return null
        if (!n.dibaca) notifikasiRepository.tandaiDibaca(user.id, n.id)
        return tujuanNotifikasi(n, user.role)
    }

    // Tombol "Tandai semua dibaca"; ketukan ganda diabaikan.
    fun tandaiSemuaDibaca() {
        val uid = pengguna.value?.id ?: return
        if (sedangMenandai.value) return
        sedangMenandai.value = true
        viewModelScope.launch {
            try {
                notifikasiRepository.tandaiSemuaDibaca(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal menandai notifikasi: ${e.toPesanIndonesia()}")
            } finally {
                sedangMenandai.value = false
            }
        }
    }

    /**
     * Langkah 1 hapus: sembunyikan dulu selama Snackbar "Urungkan" tampil.
     * @return false jika sudah disembunyikan (geseran yang sama terlapor dua kali).
     */
    fun sembunyikan(id: String): Boolean {
        if (id in disembunyikan.value) return false
        disembunyikan.update { it + id }
        return true
    }

    // Tombol "Urungkan": munculkan lagi notifikasi yang baru digeser.
    fun urungkanHapus(id: String) = disembunyikan.update { it - id }

    /**
     * Langkah 2 hapus (Snackbar ditutup tanpa "Urungkan"). Tetap disembunyikan agar tidak
     * berkedip sebelum listener menerima penghapusannya.
     */
    fun hapus(id: String) {
        val uid = pengguna.value?.id ?: return
        notifikasiRepository.hapus(uid, id)
    }

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                NotifikasiViewModel(
                    authRepository = c.authRepository,
                    notifikasiRepository = c.notifikasiRepository,
                )
            }
        }
    }
}
