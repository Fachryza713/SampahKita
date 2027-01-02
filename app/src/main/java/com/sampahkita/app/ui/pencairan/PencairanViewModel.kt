package com.sampahkita.app.ui.pencairan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.koneksi.PESAN_BUTUH_KONEKSI
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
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
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Nominal minimal satu kali pencairan. Ubah di sini saja. */
const val MIN_PENCAIRAN: Long = 10_000

/** Pilihan cepat nominal (selain "Semua saldo"). */
val NOMINAL_CEPAT = listOf(10_000L, 25_000L, 50_000L)

/** null jika valid; selain itu pesan error untuk ditampilkan. */
fun validasiNominal(nominal: Long?, saldoTersedia: Long): String? = when {
    nominal == null || nominal <= 0 -> "Masukkan nominal pencairan"
    nominal < MIN_PENCAIRAN -> "Minimal pencairan ${formatRupiah(MIN_PENCAIRAN)}"
    nominal > saldoTersedia -> "Melebihi saldo tersedia (${formatRupiah(saldoTersedia)})"
    else -> null
}

// Semua yang ditampilkan halaman Pencairan.
@Immutable
data class PencairanUiState(
    val saldo: Long = 0,
    /** Riwayat pencairan (semua status), terbaru dulu; dimuat per halaman. */
    val pengajuan: List<Transaksi> = emptyList(),
    /** Semua pengajuan yang masih menunggu validasi (tidak dibatasi halaman). */
    val menunggu: List<Transaksi> = emptyList(),
    /** true jika mungkin masih ada pengajuan lama yang belum dimuat. */
    val bisaMuatLagi: Boolean = false,
    val bankList: List<BankSampah> = emptyList(),
    val bankTerpilih: BankSampah? = null,
    /** Hanya digit, tanpa pemisah ribuan. */
    val inputNominal: String = "",
    /** Tampilkan error validasi (setelah user mengetik atau menekan Ajukan). */
    val tampilkanError: Boolean = false,
    val konfirmasi: Boolean = false,
    val isMengirim: Boolean = false,
    /** Offline: pengajuan dinonaktifkan agar tidak menggantung di antrean tulis Firestore. */
    val online: Boolean = true,
) {
    val nominal: Long? get() = inputNominal.toLongOrNull()

    /** Jumlah yang sedang diajukan dan belum divalidasi (dihitung sekali per state). */
    val sedangDiajukan: Long by lazy {
        menunggu.filter { it.status == StatusTransaksi.MENUNGGU_VALIDASI }.sumOf { it.nominal }
    }

    /** Saldo dikurangi pengajuan yang masih menunggu, agar tidak bisa mengajukan melebihi saldo. */
    val saldoTersedia: Long get() = (saldo - sedangDiajukan).coerceAtLeast(0)

    val error: String? get() = validasiNominal(nominal, saldoTersedia)

    val bisaAjukan: Boolean get() = error == null && bankTerpilih != null && !isMengirim && online
}

/** Bagian layar pencairan yang berasal dari database. */
private data class DataPencairan(
    val user: User?,
    val pengajuan: List<Transaksi>,
    val menunggu: List<Transaksi>,
    val bankList: List<BankSampah>,
    val batas: Int,
)

// Logika Pencairan: cek nominal terhadap saldo tersedia, lalu kirim pengajuan ke petugas.
@OptIn(ExperimentalCoroutinesApi::class)
class PencairanViewModel(
    private val authRepository: AuthRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val pencairanRepository: PencairanRepository,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    /** Isian form (bukan dari database). */
    private val lokal = MutableStateFlow(PencairanUiState())
    private val muatUlang = MutableStateFlow(0)

    /** Jumlah pengajuan yang dipantau; bertambah [BATAS_HALAMAN] setiap "muat lagi". */
    private val batas = MutableStateFlow(BATAS_HALAMAN)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Saldo dan status pengajuan real-time: persetujuan petugas langsung terlihat. */
    val uiState: StateFlow<UiState<PencairanUiState>> = combine(
        muatUlang.flatMapLatest { dataPencairan().asUiState() },
        lokal,
        statusKoneksi.online,
    ) { hasil, l, online ->
        hasil.map { d ->
            l.copy(
                online = online,
                saldo = d.user?.saldo ?: 0,
                pengajuan = d.pengajuan,
                menunggu = d.menunggu,
                bisaMuatLagi = d.pengajuan.size >= d.batas,
                bankList = d.bankList,
                bankTerpilih = d.bankList.firstOrNull { it.id == l.bankTerpilih?.id } ?: d.bankList.firstOrNull(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Pantau saldo, pengajuan, dan daftar Bank Sampah milik pengguna yang login.
    private fun dataPencairan(): Flow<DataPencairan> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            val pengajuan = if (uid == null) {
                flowOf(emptyList<Transaksi>() to BATAS_HALAMAN)
            } else {
                batas.flatMapLatest { n -> pencairanRepository.pengajuanSaya(uid, n).map { it to n } }
            }
            combine(
                authRepository.currentUser,
                pengajuan,
                if (uid == null) flowOf(emptyList()) else pencairanRepository.pengajuanMenunggu(uid),
                bankSampahRepository.bankSampah(),
            ) { user, (riwayat, n), menunggu, bankList -> DataPencairan(user, riwayat, menunggu, bankList, n) }
        }

    /** Form lengkap (saldo, pengajuan, bank) saat ini. */
    private val sekarang: PencairanUiState? get() = uiState.value.dataOrNull()

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    /** Dipanggil saat riwayat pengajuan di-scroll mendekati akhir. */
    fun muatLagi() {
        val s = sekarang ?: return
        // Hanya jika halaman terakhir penuh, agar tidak menambah batas berkali-kali sebelum data tiba.
        if (s.bisaMuatLagi && s.pengajuan.size >= batas.value) batas.update { it + BATAS_HALAMAN }
    }

    // Nominal diketik: hanya angka, maksimal 9 digit.
    fun onNominalChange(teks: String) = lokal.update {
        it.copy(inputNominal = teks.filter(Char::isDigit).trimStart('0').take(9), tampilkanError = true)
    }

    // Tombol nominal siap pakai.
    fun pilihNominalCepat(nominal: Long) = lokal.update {
        it.copy(inputNominal = nominal.toString(), tampilkanError = true)
    }

    // Isi nominal dengan semua saldo yang tersedia.
    fun pilihSemuaSaldo() {
        val tersedia = sekarang?.saldoTersedia ?: return
        lokal.update {
            it.copy(inputNominal = tersedia.takeIf { s -> s > 0 }?.toString().orEmpty(), tampilkanError = true)
        }
    }

    // Bank Sampah tempat uang diambil.
    fun pilihBank(bank: BankSampah) = lokal.update { it.copy(bankTerpilih = bank) }

    /** Tombol "Ajukan Pencairan": validasi dulu, lalu tampilkan dialog konfirmasi. */
    fun mintaKonfirmasi() {
        if (!statusKoneksi.online.value) {
            _pesan.trySend(PESAN_BUTUH_KONEKSI)
            return
        }
        val bisa = sekarang?.bisaAjukan == true
        lokal.update { if (bisa) it.copy(konfirmasi = true) else it.copy(tampilkanError = true) }
    }

    // Tutup dialog konfirmasi.
    fun batalKonfirmasi() = lokal.update { it.copy(konfirmasi = false) }

    // Kirim pengajuan setelah dikonfirmasi. Ditolak jika offline atau masih mengirim.
    fun ajukan() {
        // Dibaca langsung dari state lokal: uiState gabungan bisa belum diperbarui saat ketukan ganda.
        if (lokal.value.isMengirim) return
        if (!statusKoneksi.online.value) {
            lokal.update { it.copy(konfirmasi = false) }
            _pesan.trySend(PESAN_BUTUH_KONEKSI)
            return
        }
        val s = sekarang ?: return
        val nominal = s.nominal ?: return
        val bank = s.bankTerpilih ?: return
        // Cek di HP: nominal ≤ saldo − pengajuan yang masih menunggu (lihat saldoTersedia).
        if (!s.bisaAjukan) return
        lokal.update { it.copy(konfirmasi = false, isMengirim = true) }
        viewModelScope.launch {
            try {
                val nasabah = authRepository.currentUser.first()
                    ?: throw OperasiGagalException("Sesi berakhir, silakan masuk lagi")
                pencairanRepository.ajukan(nasabah, nominal, bank)
                lokal.update { it.copy(inputNominal = "", tampilkanError = false) }
                _pesan.send("Pengajuan ${formatRupiah(nominal)} terkirim. Menunggu validasi petugas.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal mengajukan: ${e.toPesanIndonesia()}")
            } finally {
                lokal.update { it.copy(isMengirim = false) }
            }
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PencairanViewModel(
                    authRepository = c.authRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    pencairanRepository = c.pencairanRepository,
                    statusKoneksi = c.statusKoneksi,
                )
            }
        }
    }
}
