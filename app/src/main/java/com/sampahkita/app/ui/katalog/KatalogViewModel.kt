package com.sampahkita.app.ui.katalog

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.formatAngkaJumlah
import com.sampahkita.app.ui.common.map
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
import kotlin.math.roundToLong

/** Langkah dan batas per kategori; angkanya sama untuk kg maupun liter. */
const val LANGKAH_KG = 0.5
const val MAKS_KG = 100.0

@Immutable
data class KatalogUiState(
    val bankList: List<BankSampah> = emptyList(),
    val bankTerpilih: BankSampah? = null,
    /** Kategori dengan harga sesuai [bankTerpilih]. */
    val kategori: List<KategoriSampah> = emptyList(),
    /** kategoriId → perkiraan jumlah dalam satuan kategori, selalu 0..[MAKS_KG]. */
    val berat: Map<String, Double> = emptyMap(),
    /** kategoriId → teks di kolom input (boleh sedang diketik, mis. "1,"). */
    val inputTeks: Map<String, String> = emptyMap(),
    /** kategoriId yang inputnya sempat melebihi [MAKS_KG]. */
    val melebihiMaks: Set<String> = emptySet(),
) {
    /** Total estimasi; dihitung sekali per state, sekalipun dibaca berkali-kali saat rekomposisi. */
    val totalEstimasi: Long by lazy {
        kategori.sumOf { k -> (berat[k.id] ?: 0.0) * k.hargaPerKg }.roundToLong()
    }

    val itemTerisi: Map<String, Double> by lazy { berat.filterValues { it > 0.0 } }
}

/** Bagian layar katalog yang berasal dari database. */
private data class DataKatalog(
    val bankList: List<BankSampah>,
    val bankTerpilih: BankSampah?,
    val kategori: List<KategoriSampah>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class KatalogViewModel(
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
) : ViewModel() {

    /** Isian simulasi (bukan dari database). */
    private val lokal = MutableStateFlow(KatalogUiState())
    private val bankDipilihId = MutableStateFlow<String?>(null)
    private val muatUlang = MutableStateFlow(0)

    /** Daftar bank & harga real-time: harga baru dari petugas langsung terlihat. */
    val uiState: StateFlow<UiState<KatalogUiState>> = combine(
        muatUlang.flatMapLatest { dataKatalog().asUiState { it.bankList.isEmpty() || it.kategori.isEmpty() } },
        lokal,
    ) { hasil, l ->
        hasil.map { d -> l.copy(bankList = d.bankList, bankTerpilih = d.bankTerpilih, kategori = d.kategori) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private fun dataKatalog(): Flow<DataKatalog> {
        val banks = bankSampahRepository.bankSampah()
        val terpilih = combine(banks, bankDipilihId) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }
        val kategori = terpilih.map { it?.id }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else kategoriRepository.kategori(id) }
        return combine(banks, terpilih, kategori) { list, bank, k -> DataKatalog(list, bank, k) }
    }

    fun pilihBank(bank: BankSampah) {
        bankDipilihId.value = bank.id
    }

    fun cobaLagi() = muatUlang.update { it + 1 }

    fun tambah(kategoriId: String) = ubahBerat(kategoriId) { it + LANGKAH_KG }

    fun kurangi(kategoriId: String) = ubahBerat(kategoriId) { it - LANGKAH_KG }

    /** Input diketik: terima angka dengan koma/titik desimal. */
    fun onInputBerat(kategoriId: String, teks: String) {
        val bersih = teks.filter { it.isDigit() || it == ',' || it == '.' }.take(5)
        val angka = bersih.replace(',', '.').toDoubleOrNull() ?: 0.0
        val melebihi = angka > MAKS_KG
        val berat = angka.coerceIn(0.0, MAKS_KG)
        lokal.update { s ->
            s.copy(
                berat = s.berat + (kategoriId to berat),
                inputTeks = s.inputTeks + (kategoriId to if (melebihi) formatAngkaJumlah(MAKS_KG) else bersih),
                melebihiMaks = if (melebihi) s.melebihiMaks + kategoriId else s.melebihiMaks - kategoriId,
            )
        }
    }

    fun reset() = lokal.update { it.copy(berat = emptyMap(), inputTeks = emptyMap(), melebihiMaks = emptySet()) }

    private fun ubahBerat(kategoriId: String, ubah: (Double) -> Double) {
        lokal.update { s ->
            val baru = ubah(s.berat[kategoriId] ?: 0.0).coerceIn(0.0, MAKS_KG)
            s.copy(
                berat = s.berat + (kategoriId to baru),
                inputTeks = s.inputTeks + (kategoriId to if (baru == 0.0) "" else formatAngkaJumlah(baru)),
                melebihiMaks = s.melebihiMaks - kategoriId,
            )
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                KatalogViewModel(
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                )
            }
        }
    }
}
