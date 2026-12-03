package com.sampahkita.app.ui.tabungan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BATAS_HALAMAN
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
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
import java.time.YearMonth

enum class FilterTabungan(val label: String) {
    SEMUA("Semua"),
    SETOR("Setor"),
    PENCAIRAN("Pencairan"),
}

/** Satu kelompok bulan, mis. "2026-11" berisi transaksi November 2026. */
data class KelompokBulan(val bulan: YearMonth, val transaksi: List<Transaksi>)

data class TabunganUiState(
    val user: User? = null,
    val semua: List<Transaksi> = emptyList(),
    val filter: FilterTabungan = FilterTabungan.SEMUA,
    val terpilih: Transaksi? = null,
    val kategori: List<KategoriSampah> = emptyList(),
    val bankList: List<BankSampah> = emptyList(),
    val bulanIni: YearMonth = YearMonth.now(),
    /** true jika mungkin masih ada transaksi lama yang belum dimuat. */
    val bisaMuatLagi: Boolean = false,
) {
    val kelompok: List<KelompokBulan>
        get() = kelompokkanPerBulan(
            semua.filter {
                when (filter) {
                    FilterTabungan.SEMUA -> true
                    FilterTabungan.SETOR -> it.jenis == JenisTransaksi.SETOR
                    FilterTabungan.PENCAIRAN -> it.jenis == JenisTransaksi.PENCAIRAN
                }
            },
        )

    val setoranBulanIni: Int
        get() = jumlahSetoranBulan(semua, bulanIni)

    fun kategoriById(id: String) = kategori.firstOrNull { it.id == id }

    fun bankById(id: String?) = bankList.firstOrNull { it.id == id }
}

/** Urutkan terbaru dulu, lalu kelompokkan per bulan. Tanggal berformat "yyyy-MM-dd HH:mm". */
fun kelompokkanPerBulan(transaksi: List<Transaksi>): List<KelompokBulan> =
    transaksi
        .sortedByDescending { it.tanggal }
        .groupBy { YearMonth.parse(it.tanggal.take(7)) }
        .map { (bulan, list) -> KelompokBulan(bulan, list) }

fun jumlahSetoranBulan(transaksi: List<Transaksi>, bulan: YearMonth): Int =
    transaksi.count { it.jenis == JenisTransaksi.SETOR && it.tanggal.startsWith(bulan.toString()) }

/** Bagian layar tabungan yang berasal dari database. */
private data class DataTabungan(
    val user: User?,
    val transaksi: List<Transaksi>,
    val kategori: List<KategoriSampah>,
    val bankList: List<BankSampah>,
    val batas: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TabunganViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
) : ViewModel() {

    /** Filter dan transaksi yang dibuka (bukan dari database). */
    private val lokal = MutableStateFlow(TabunganUiState())

    /** Jumlah transaksi yang dipantau; bertambah [BATAS_HALAMAN] setiap "muat lagi". */
    private val batas = MutableStateFlow(BATAS_HALAMAN)
    private val muatUlang = MutableStateFlow(0)

    /** Saldo dan riwayat real-time: setoran yang dikonfirmasi petugas langsung muncul. */
    val uiState: StateFlow<UiState<TabunganUiState>> = combine(
        muatUlang.flatMapLatest { dataTabungan().asUiState() },
        lokal,
    ) { hasil, l ->
        hasil.map { d ->
            l.copy(
                user = d.user,
                semua = d.transaksi,
                kategori = d.kategori,
                bankList = d.bankList,
                bisaMuatLagi = d.transaksi.size >= d.batas,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private fun dataTabungan(): Flow<DataTabungan> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            val riwayat = if (uid == null) {
                flowOf(emptyList<Transaksi>() to BATAS_HALAMAN)
            } else {
                batas.flatMapLatest { n -> transaksiRepository.riwayat(uid, n).map { it to n } }
            }
            combine(
                authRepository.currentUser,
                riwayat,
                kategoriRepository.kategori(null),
                bankSampahRepository.bankSampah(),
            ) { user, (transaksi, n), kategori, bankList ->
                DataTabungan(user, transaksi, kategori, bankList, n)
            }
        }

    /** Dipanggil saat daftar di-scroll mendekati akhir. */
    fun muatLagi() {
        val s = uiState.value.dataOrNull() ?: return
        // Hanya jika halaman terakhir penuh, agar tidak menambah batas berkali-kali sebelum data tiba.
        if (s.bisaMuatLagi && s.semua.size >= batas.value) batas.update { it + BATAS_HALAMAN }
    }

    fun cobaLagi() = muatUlang.update { it + 1 }

    fun pilihFilter(filter: FilterTabungan) = lokal.update { it.copy(filter = filter) }

    fun pilihTransaksi(transaksi: Transaksi?) = lokal.update { it.copy(terpilih = transaksi) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                TabunganViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    transaksiRepository = c.transaksiRepository,
                )
            }
        }
    }
}
