package com.sampahkita.app.ui.petugas.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.petugas.PengajuanItem
import com.sampahkita.app.ui.petugas.StatHarian
import com.sampahkita.app.ui.petugas.pengajuanMenunggu
import com.sampahkita.app.ui.petugas.statHarian
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomePetugasUiState(
    val petugas: User? = null,
    val unit: BankSampah? = null,
    val stat: StatHarian = StatHarian(),
    /** Semua pengajuan menunggu (layar menampilkan maks 3). */
    val pengajuan: List<PengajuanItem> = emptyList(),
)

class HomePetugasViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
) : ViewModel() {

    private val banks = MutableStateFlow<List<BankSampah>>(emptyList())

    init {
        viewModelScope.launch { banks.value = bankSampahRepository.getBankSampah() }
    }

    val uiState: StateFlow<HomePetugasUiState> = combine(
        authRepository.currentUser,
        transaksiRepository.riwayat,
        userRepository.semuaUser,
        banks,
    ) { petugas, transaksi, users, bankList ->
        HomePetugasUiState(
            petugas = petugas,
            unit = bankList.firstOrNull { it.id == petugas?.bankSampahId },
            stat = statHarian(transaksi, petugas?.bankSampahId, LocalDate.now()),
            pengajuan = pengajuanMenunggu(transaksi, users, bankList),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomePetugasUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HomePetugasViewModel(
                    authRepository = c.authRepository,
                    userRepository = c.userRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    transaksiRepository = c.transaksiRepository,
                )
            }
        }
    }
}
