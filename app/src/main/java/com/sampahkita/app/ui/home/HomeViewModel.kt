package com.sampahkita.app.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.NotifikasiRepository
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.domain.StatusOperasional
import com.sampahkita.app.domain.statusOperasional
import com.sampahkita.app.domain.tickerMenit
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.notifikasi.jumlahBelumDibaca
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Jumlah transaksi di "Aktivitas Terakhir". */
private const val JUMLAH_AKTIVITAS = 3

// Semua yang ditampilkan beranda nasabah.
@Immutable
data class HomeUiState(
    val user: User? = null,
    /** Harga hari ini di [bankTerdekat]. */
    val kategori: List<KategoriSampah> = emptyList(),
    val bankTerdekat: BankSampah? = null,
    /** Status buka [bankTerdekat] pada menit ini (diperbarui tiap menit). */
    val statusBankTerdekat: StatusOperasional? = null,
    val semuaBank: List<BankSampah> = emptyList(),
    val transaksiTerakhir: List<Transaksi> = emptyList(),
    /** Tiket setor yang masih MENUNGGU, ditampilkan sebagai kartu kecil. */
    val tiketAktif: TiketSetor? = null,
)

// Logika beranda: menggabungkan profil, harga, Bank Sampah, transaksi, dan tiket menjadi satu state.
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
    private val tiketRepository: TiketRepository,
    notifikasiRepository: NotifikasiRepository,
) : ViewModel() {

    /** Dinaikkan untuk memasang ulang listener (pull-to-refresh / coba lagi). */
    private val muatUlang = MutableStateFlow(0)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** Semua bagian beranda real-time: saldo, harga, tiket aktif, dan aktivitas ikut berubah sendiri. */
    val uiState: StateFlow<UiState<HomeUiState>> = muatUlang
        .flatMapLatest { dataBeranda().asUiState() }
        .onEach { _isRefreshing.value = false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Pantau semua data beranda sekaligus. Harga diambil dari Bank Sampah urutan pertama (terdekat).
    private fun dataBeranda(): Flow<HomeUiState> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) return@flatMapLatest flowOf(HomeUiState())
            val bank = bankSampahRepository.bankSampah()
            val kategori = bank.map { it.firstOrNull()?.id }.distinctUntilChanged()
                .flatMapLatest { kategoriRepository.kategori(it) }
            val data = combine(
                authRepository.currentUser,
                bank,
                kategori,
                transaksiRepository.riwayat(uid, JUMLAH_AKTIVITAS),
                tiketRepository.tiketAktif(uid),
            ) { user, semuaBank, k, transaksi, tiket ->
                HomeUiState(
                    user = user,
                    kategori = k,
                    bankTerdekat = semuaBank.firstOrNull(),
                    semuaBank = semuaBank,
                    transaksiTerakhir = transaksi,
                    tiketAktif = tiket,
                )
            }
            // Badge Buka/Tutup bank terdekat berubah sendiri setiap pergantian menit.
            combine(data, tickerMenit()) { s, sekarang ->
                s.copy(statusBankTerdekat = s.bankTerdekat?.let { statusOperasional(it, sekarang) })
            }
        }

    /** Badge lonceng (real-time). */
    val jumlahBelumDibaca: StateFlow<Int> = jumlahBelumDibaca(authRepository, notifikasiRepository)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Dipanggil oleh pull-to-refresh dan tombol "Coba lagi". */
    fun refresh() {
        _isRefreshing.value = true
        muatUlang.update { it + 1 }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HomeViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    transaksiRepository = c.transaksiRepository,
                    tiketRepository = c.tiketRepository,
                    notifikasiRepository = c.notifikasiRepository,
                )
            }
        }
    }
}
