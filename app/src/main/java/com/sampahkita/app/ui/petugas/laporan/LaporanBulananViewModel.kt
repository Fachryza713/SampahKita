package com.sampahkita.app.ui.petugas.laporan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class LaporanBulananViewModel(
    private val authRepository: AuthRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val userRepository: UserRepository,
    private val kategoriRepository: KategoriRepository,
    private val transaksiRepository: TransaksiRepository,
    bulanAwal: YearMonth = YearMonth.now(),
) : ViewModel() {

    private val bulanMaks = bulanAwal
    private val muatUlang = MutableStateFlow(0)
    private val _bulanDipilih = MutableStateFlow(bulanAwal)
    val bulanDipilih: StateFlow<YearMonth> = _bulanDipilih

    val bisaBulanBerikutnya: StateFlow<Boolean> = _bulanDipilih
        .map { it.isBefore(bulanMaks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val uiState: StateFlow<UiState<LaporanBulanan>> = combine(muatUlang, _bulanDipilih) { _, bulan -> bulan }
        .flatMapLatest { bulan -> muatLaporan(bulan).asUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private fun muatLaporan(bulan: YearMonth): Flow<LaporanBulanan> =
        authRepository.currentUser.distinctUntilChanged().flatMapLatest { petugas ->
            val unitId = petugas?.bankSampahId
            combine(
                bankSampahRepository.bankSampah(),
                userRepository.daftarNasabah(),
                kategoriRepository.kategori(unitId),
                if (unitId == null) flowOf(emptyList()) else transaksiRepository.transaksiUnitBulan(unitId, bulan),
            ) { banks, nasabah, kategori, transaksi ->
                hitungLaporanBulanan(
                    bulan = bulan,
                    unit = banks.firstOrNull { it.id == unitId },
                    nasabah = nasabah,
                    kategori = kategori,
                    transaksiBulan = transaksi,
                )
            }
        }

    fun bulanSebelumnya() {
        _bulanDipilih.update { it.minusMonths(1) }
    }

    fun bulanBerikutnya() {
        _bulanDipilih.update { if (it.isBefore(bulanMaks)) it.plusMonths(1) else it }
    }

    fun cobaLagi() = muatUlang.update { it + 1 }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                LaporanBulananViewModel(
                    authRepository = c.authRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    userRepository = c.userRepository,
                    kategoriRepository = c.kategoriRepository,
                    transaksiRepository = c.transaksiRepository,
                )
            }
        }
    }
}
