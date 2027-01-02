package com.sampahkita.app.ui.petugas.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BATAS_HALAMAN
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.NotifikasiRepository
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.notifikasi.jumlahBelumDibaca
import com.sampahkita.app.ui.petugas.PengajuanItem
import com.sampahkita.app.ui.petugas.StatHarian
import com.sampahkita.app.ui.petugas.pengajuanMenunggu
import com.sampahkita.app.ui.petugas.statHarian
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Semua yang ditampilkan beranda petugas.
@Immutable
data class HomePetugasUiState(
    val petugas: User? = null,
    val unit: BankSampah? = null,
    val stat: StatHarian = StatHarian(),
    /** Pengajuan menunggu, maks [BATAS_HALAMAN] terlama (layar menampilkan maks 3). */
    val pengajuan: List<PengajuanItem> = emptyList(),
    /** true jika mungkin ada lebih dari [pengajuan] (batas halaman tercapai). */
    val pengajuanTerpotong: Boolean = false,
)

// Logika beranda petugas: statistik setoran dan pengajuan di unitnya.
@OptIn(ExperimentalCoroutinesApi::class)
class HomePetugasViewModel(
    private val authRepository: AuthRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
    private val pencairanRepository: PencairanRepository,
    notifikasiRepository: NotifikasiRepository,
) : ViewModel() {

    private val muatUlang = MutableStateFlow(0)

    /** Statistik dan pengajuan real-time: setoran/pengajuan baru langsung terhitung. */
    val uiState: StateFlow<UiState<HomePetugasUiState>> = muatUlang
        .flatMapLatest { dataBeranda().asUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Pantau setoran hari ini dan pengajuan yang menunggu. Petugas tanpa unit mendapat daftar kosong.
    private fun dataBeranda(): Flow<HomePetugasUiState> =
        authRepository.currentUser.distinctUntilChanged().flatMapLatest { petugas ->
            val unitId = petugas?.bankSampahId
            val hariIni = LocalDate.now()
            combine(
                bankSampahRepository.bankSampah(),
                if (unitId == null) flowOf(emptyList()) else transaksiRepository.setoranUnit(unitId, hariIni),
                if (petugas?.role == Role.PETUGAS) pencairanRepository.daftarMenunggu() else flowOf(emptyList()),
            ) { bankList, setoran, menunggu ->
                HomePetugasUiState(
                    petugas = petugas,
                    unit = bankList.firstOrNull { it.id == unitId },
                    stat = statHarian(setoran, unitId, hariIni),
                    pengajuan = pengajuanMenunggu(menunggu, bankList),
                    pengajuanTerpotong = menunggu.size >= BATAS_HALAMAN,
                )
            }
        }

    /** Badge lonceng (real-time). */
    val jumlahBelumDibaca: StateFlow<Int> = jumlahBelumDibaca(authRepository, notifikasiRepository)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HomePetugasViewModel(
                    authRepository = c.authRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    transaksiRepository = c.transaksiRepository,
                    pencairanRepository = c.pencairanRepository,
                    notifikasiRepository = c.notifikasiRepository,
                )
            }
        }
    }
}
