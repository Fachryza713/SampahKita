package com.sampahkita.app.ui.tabungan

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.BATAS_HALAMAN
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.map
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Tab filter riwayat.
enum class FilterTabungan(val label: String) {
    SEMUA("Semua"),
    SETOR("Setor"),
    PENCAIRAN("Pencairan"),
}

/** Satu kelompok bulan, mis. "2026-11" berisi transaksi November 2026. */
@Immutable
data class KelompokBulan(val bulan: YearMonth, val transaksi: List<Transaksi>)

// Semua yang ditampilkan Buku Tabungan.
@Immutable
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
    /** Tiket setor yang masih MENUNGGU dipindai; QR-nya bisa dibuka lagi dari sini. */
    val tiketMenunggu: List<TiketSetor> = emptyList(),
) {
    /** Dihitung sekali per state (urut + kelompok per bulan), sekalipun dibaca berkali-kali. */
    val kelompok: List<KelompokBulan> by lazy {
        kelompokkanPerBulan(
            semua.filter {
                when (filter) {
                    FilterTabungan.SEMUA -> true
                    FilterTabungan.SETOR -> it.jenis == JenisTransaksi.SETOR
                    FilterTabungan.PENCAIRAN -> it.jenis == JenisTransaksi.PENCAIRAN
                }
            },
        )
    }

    // Jumlah setoran pada bulan berjalan.
    val setoranBulanIni: Int by lazy { jumlahSetoranBulan(semua, bulanIni) }

    // Cari kategori dari id-nya.
    fun kategoriById(id: String) = kategori.firstOrNull { it.id == id }

    // Cari Bank Sampah dari id-nya.
    fun bankById(id: String?) = bankList.firstOrNull { it.id == id }
}

/** Urutkan terbaru dulu, lalu kelompokkan per bulan. Tanggal berformat "yyyy-MM-dd HH:mm". */
fun kelompokkanPerBulan(transaksi: List<Transaksi>): List<KelompokBulan> =
    transaksi
        .sortedByDescending { it.tanggal }
        .groupBy { YearMonth.parse(it.tanggal.take(7)) }
        .map { (bulan, list) -> KelompokBulan(bulan, list) }

// Hitung berapa kali setor pada satu bulan.
fun jumlahSetoranBulan(transaksi: List<Transaksi>, bulan: YearMonth): Int =
    transaksi.count { it.jenis == JenisTransaksi.SETOR && it.tanggal.startsWith(bulan.toString()) }

/** Bagian layar tabungan yang berasal dari database. */
private data class DataTabungan(
    val user: User?,
    val transaksi: List<Transaksi>,
    val kategori: List<KategoriSampah>,
    val bankList: List<BankSampah>,
    val batas: Int,
    val tiketMenunggu: List<TiketSetor>,
)

// Logika Buku Tabungan: riwayat per halaman, filter, dan detail transaksi.
@OptIn(ExperimentalCoroutinesApi::class)
class TabunganViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val transaksiRepository: TransaksiRepository,
    private val tiketRepository: TiketRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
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
                tiketMenunggu = d.tiketMenunggu,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Pantau profil, riwayat, kategori, Bank Sampah, dan tiket yang masih menunggu.
    private fun dataTabungan(): Flow<DataTabungan> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            val riwayat = if (uid == null) {
                flowOf(emptyList<Transaksi>() to BATAS_HALAMAN)
            } else {
                batas.flatMapLatest { n -> transaksiRepository.riwayat(uid, n).map { it to n } }
            }
            val tiketMenunggu = if (uid == null) {
                flowOf(emptyList())
            } else {
                tiketRepository.tiketSaya(uid).map { list -> list.filter { it.status == StatusTiket.MENUNGGU } }
            }
            combine(
                authRepository.currentUser,
                riwayat,
                kategoriRepository.kategori(null),
                bankSampahRepository.bankSampah(),
                tiketMenunggu,
            ) { user, (transaksi, n), kategori, bankList, tiket ->
                DataTabungan(user, transaksi, kategori, bankList, n, tiket)
            }
        }

    // Jika dibuka dari notifikasi, langsung tampilkan transaksinya.
    init {
        bukaDariNotifikasi()
    }

    /** Dibuka dari notifikasi: langsung tampilkan detail transaksinya. */
    private fun bukaDariNotifikasi() {
        val transaksiId = savedStateHandle.get<String>(Screen.Tabungan.ARG_TRANSAKSI_ID)
        val tiketId = savedStateHandle.get<String>(Screen.Tabungan.ARG_TIKET_ID)
        if (transaksiId == null && tiketId == null) return
        viewModelScope.launch {
            val data = uiState.first { it !is UiState.Loading }.dataOrNull() ?: return@launch
            val cocok: (Transaksi) -> Boolean = {
                (transaksiId != null && it.id == transaksiId) || (tiketId != null && it.tiketId == tiketId)
            }
            // Tidak ada di halaman yang dimuat (transaksi lama) → cari langsung di server.
            val transaksi = data.semua.firstOrNull(cocok) ?: data.user?.id?.let { uid ->
                try {
                    transaksiRepository.cariTransaksi(uid, transaksiId, tiketId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("TabunganViewModel", "Transaksi dari notifikasi tidak ditemukan", e)
                    null
                }
            }
            // Jangan dibuka lagi saat layar dibuat ulang.
            savedStateHandle[Screen.Tabungan.ARG_TRANSAKSI_ID] = null
            savedStateHandle[Screen.Tabungan.ARG_TIKET_ID] = null
            transaksi?.let(::pilihTransaksi)
        }
    }

    /** Dipanggil saat daftar di-scroll mendekati akhir. */
    fun muatLagi() {
        val s = uiState.value.dataOrNull() ?: return
        // Hanya jika halaman terakhir penuh, agar tidak menambah batas berkali-kali sebelum data tiba.
        if (s.bisaMuatLagi && s.semua.size >= batas.value) batas.update { it + BATAS_HALAMAN }
    }

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Ganti tab Semua / Setor / Pencairan.
    fun pilihFilter(filter: FilterTabungan) = lokal.update { it.copy(filter = filter) }

    // Buka detail transaksi; null = tutup.
    fun pilihTransaksi(transaksi: Transaksi?) = lokal.update { it.copy(terpilih = transaksi) }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                TabunganViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    transaksiRepository = c.transaksiRepository,
                    tiketRepository = c.tiketRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
