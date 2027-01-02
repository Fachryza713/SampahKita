package com.sampahkita.app.ui.petugas.validasi

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.koneksi.PESAN_BUTUH_KONEKSI
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.repository.BATAS_HALAMAN
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.PencairanRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.map
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.ui.petugas.PengajuanItem
import com.sampahkita.app.ui.petugas.pengajuanMenunggu
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Semua yang ditampilkan halaman Validasi.
@Immutable
data class ValidasiUiState(
    val pengajuan: List<PengajuanItem> = emptyList(),
    /** Pengajuan yang sedang diisi alasan penolakannya. */
    val ditolak: PengajuanItem? = null,
    val alasan: String = "",
    /** id transaksi yang sedang diproses (tombol dinonaktifkan). */
    val diproses: String? = null,
    /** Offline: setujui/tolak dinonaktifkan agar transaksi saldo tidak menggantung. */
    val online: Boolean = true,
    /** true jika mungkin masih ada pengajuan yang belum dimuat. */
    val bisaMuatLagi: Boolean = false,
)

// Logika Validasi: setujui (saldo dipotong) atau tolak (wajib isi alasan).
@OptIn(ExperimentalCoroutinesApi::class)
class ValidasiPencairanViewModel(
    private val authRepository: AuthRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val pencairanRepository: PencairanRepository,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    /** Dialog tolak dan tombol yang sedang diproses (bukan dari database). */
    private val lokal = MutableStateFlow(ValidasiUiState())
    private val muatUlang = MutableStateFlow(0)

    /** Jumlah pengajuan yang dipantau; bertambah [BATAS_HALAMAN] setiap "muat lagi". */
    private val batas = MutableStateFlow(BATAS_HALAMAN)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Pengajuan real-time: yang diproses petugas lain langsung hilang dari daftar. */
    val uiState: StateFlow<UiState<ValidasiUiState>> = combine(
        muatUlang.flatMapLatest {
            val menunggu = batas.flatMapLatest { n -> pencairanRepository.daftarMenunggu(n).map { it to n } }
            combine(menunggu, bankSampahRepository.bankSampah()) { (transaksi, n), bankList ->
                pengajuanMenunggu(transaksi, bankList) to (transaksi.size >= n)
            }.asUiState { it.first.isEmpty() }
        },
        lokal,
        statusKoneksi.online,
    ) { hasil, l, online ->
        hasil.map { (pengajuan, bisaMuatLagi) ->
            l.copy(pengajuan = pengajuan, online = online, bisaMuatLagi = bisaMuatLagi)
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    /** Dipanggil saat daftar di-scroll mendekati akhir. */
    fun muatLagi() {
        val s = uiState.value.dataOrNull() ?: return
        // pengajuan = halaman yang sudah dimuat; hanya tambah batas jika halaman itu penuh.
        if (s.bisaMuatLagi && s.pengajuan.size >= batas.value) batas.update { it + BATAS_HALAMAN }
    }

    /** false (dan tampilkan pesan) jika offline. */
    private fun cekOnline(): Boolean {
        val online = statusKoneksi.online.value
        if (!online) _pesan.trySend(PESAN_BUTUH_KONEKSI)
        return online
    }

    // Setujui pencairan; saldo dicek dan dipotong di database, bukan di HP.
    fun setujui(item: PengajuanItem) {
        if (lokal.value.diproses != null || !cekOnline()) return
        lokal.update { it.copy(diproses = item.transaksi.id) }
        viewModelScope.launch {
            val t = item.transaksi
            try {
                val petugas = authRepository.currentUser.first()
                    ?: throw OperasiGagalException("Sesi berakhir, silakan masuk lagi")
                // Cek saldo + potong saldo terjadi di dalam satu transaksi Firestore.
                pencairanRepository.setujui(t.id, petugas)
                _pesan.send("Pencairan ${formatRupiah(t.nominal)} untuk ${item.namaNasabah} disetujui.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send(e.toPesanIndonesia())
            } finally {
                lokal.update { it.copy(diproses = null) }
            }
        }
    }

    // Buka dialog alasan penolakan.
    fun mulaiTolak(item: PengajuanItem) = lokal.update { it.copy(ditolak = item, alasan = "") }

    // Alasan diketik, maksimal 120 karakter.
    fun onAlasanChange(teks: String) = lokal.update { it.copy(alasan = teks.take(120)) }

    // Tutup dialog tanpa menolak.
    fun batalTolak() = lokal.update { it.copy(ditolak = null, alasan = "") }

    // Kirim penolakan beserta alasannya; saldo nasabah tidak berubah.
    fun konfirmasiTolak() {
        val l = lokal.value
        val item = l.ditolak ?: return
        val alasan = l.alasan.trim()
        if (alasan.isEmpty() || l.diproses != null || !cekOnline()) return
        lokal.update { it.copy(ditolak = null, alasan = "", diproses = item.transaksi.id) }
        viewModelScope.launch {
            try {
                val petugas = authRepository.currentUser.first()
                    ?: throw OperasiGagalException("Sesi berakhir, silakan masuk lagi")
                pencairanRepository.tolak(item.transaksi.id, petugas, alasan)
                _pesan.send("Pengajuan ${item.namaNasabah} ditolak.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send(e.toPesanIndonesia())
            } finally {
                lokal.update { it.copy(diproses = null) }
            }
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ValidasiPencairanViewModel(
                    authRepository = c.authRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    pencairanRepository = c.pencairanRepository,
                    statusKoneksi = c.statusKoneksi,
                )
            }
        }
    }
}
