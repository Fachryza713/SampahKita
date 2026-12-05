package com.sampahkita.app.ui.peta

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.isBukaPada
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalTime

/** Bank Sampah beserta status buka saat ini. */
@Immutable
data class BankSampahItem(val bank: BankSampah, val isBuka: Boolean)

@Immutable
data class PetaUiState(
    val query: String = "",
    /** Urutkan dari yang terdekat (jika mati, atau lokasi HP belum ada: urut nama A–Z). */
    val filterTerdekat: Boolean = true,
    val filterBukaSekarang: Boolean = false,
    val semua: List<BankSampahItem> = emptyList(),
    val terpilih: BankSampahItem? = null,
) {
    /** Daftar setelah pencarian dan filter diterapkan (dihitung sekali per state). */
    val hasil: List<BankSampahItem> by lazy {
        val q = query.trim()
        semua
            .filter { q.isEmpty() || it.bank.nama.contains(q, true) || it.bank.alamat.contains(q, true) }
            .filter { !filterBukaSekarang || it.isBuka }
            .let { list ->
                if (filterTerdekat) list.sortedBy { it.bank.jarakKm } else list.sortedBy { it.bank.nama }
            }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PetaViewModel(
    private val bankSampahRepository: BankSampahRepository,
    private val lokasiProvider: LokasiProvider,
) : ViewModel() {

    /** Pencarian, filter, dan bank yang dipilih (bukan dari database). */
    private val lokal = MutableStateFlow(PetaUiState())
    private val muatUlang = MutableStateFlow(0)

    /** Izin lokasi cukup diminta sekali selama layar ini hidup. */
    var sudahMintaIzinLokasi = false
        private set

    val uiState: StateFlow<UiState<PetaUiState>> = combine(
        muatUlang.flatMapLatest { bankSampahRepository.bankSampah().asUiState { it.isEmpty() } },
        lokal,
    ) { hasil, l ->
        val sekarang = LocalTime.now()
        hasil.map { banks -> l.copy(semua = banks.map { BankSampahItem(it, it.isBukaPada(sekarang)) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun izinLokasiDiberikan(): Boolean = lokasiProvider.izinDiberikan()

    fun tandaiSudahMintaIzin() {
        sudahMintaIzinLokasi = true
    }

    /** Ambil lokasi terbaru; daftar ikut diurutkan ulang dari yang terdekat. */
    fun perbaruiLokasi() = lokasiProvider.perbarui()

    fun cobaLagi() = muatUlang.update { it + 1 }

    fun onQueryChange(query: String) = lokal.update { it.copy(query = query) }

    fun toggleTerdekat() = lokal.update { it.copy(filterTerdekat = !it.filterTerdekat) }

    fun toggleBukaSekarang() = lokal.update { it.copy(filterBukaSekarang = !it.filterBukaSekarang) }

    /** Tombol di hasil kosong: kosongkan pencarian dan filter "Buka Sekarang". */
    fun hapusPencarian() = lokal.update { it.copy(query = "", filterBukaSekarang = false) }

    fun pilih(item: BankSampahItem?) = lokal.update { it.copy(terpilih = item) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PetaViewModel(
                    bankSampahRepository = c.bankSampahRepository,
                    lokasiProvider = c.lokasiProvider,
                )
            }
        }
    }
}
