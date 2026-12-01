package com.sampahkita.app.ui.home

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
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val user: User? = null,
    val kategori: List<KategoriSampah> = emptyList(),
    val bankTerdekat: BankSampah? = null,
    val semuaBank: List<BankSampah> = emptyList(),
    val transaksiTerakhir: List<Transaksi> = emptyList(),
    /** Tiket setor yang masih MENUNGGU, ditampilkan sebagai kartu kecil. */
    val tiketAktif: TiketSetor? = null,
)

class HomeViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
    private val tiketRepository: TiketRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            tiketRepository.tiketAktif.collect { tiket ->
                _uiState.update { it.copy(tiketAktif = tiket) }
            }
        }
    }

    /** Dipanggil oleh pull-to-refresh. */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            delay(500) // simulasi jaringan
            val user = authRepository.currentUser.first()
            val kategori = kategoriRepository.getKategori()
            val semuaBank = bankSampahRepository.getBankSampah()
            val transaksi = transaksiRepository.riwayatNasabah(user?.id.orEmpty()).first().take(3)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    user = user,
                    kategori = kategori,
                    bankTerdekat = semuaBank.firstOrNull(),
                    semuaBank = semuaBank,
                    transaksiTerakhir = transaksi,
                )
            }
        }
    }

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
                )
            }
        }
    }
}
