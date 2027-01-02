package com.sampahkita.app.ui.tiket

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
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.totalSatuan
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.navigation.Screen
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.map
import com.sampahkita.app.ui.common.toPesanIndonesia
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToLong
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Langkah, batas, dan jumlah awal per kategori; angkanya sama untuk kg maupun liter. */
private const val LANGKAH_KG = 0.5
private const val MAKS_KG = 100.0
private const val BERAT_AWAL_KG = 1.0

// Format waktu yang dipakai semua data: "2026-11-18 10:15".
private val FORMAT_WAKTU_TIKET: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** Hitung mundur masa berlaku, mis. "23:41:07"; null jika sudah lewat atau format tidak dikenal. */
fun teksSisaWaktu(berlakuSampai: String, sekarang: LocalDateTime): String? {
    val batas = runCatching { LocalDateTime.parse(berlakuSampai, FORMAT_WAKTU_TIKET) }.getOrNull() ?: return null
    val sisa = Duration.between(sekarang, batas)
    if (sisa.isNegative || sisa.isZero) return null
    val detik = sisa.seconds
    return String.format(Locale.ROOT, "%02d:%02d:%02d", detik / 3600, (detik % 3600) / 60, detik % 60)
}

// Semua yang ditampilkan halaman Setor Sampah.
@Immutable
data class TiketSetorUiState(
    val bankList: List<BankSampah> = emptyList(),
    val bankTerpilih: BankSampah? = null,
    /** Kategori dengan harga sesuai [bankTerpilih]. */
    val kategori: List<KategoriSampah> = emptyList(),
    /** Kategori yang dipilih → perkiraan jumlah dalam satuan kategori. */
    val dipilih: Map<String, Double> = emptyMap(),
    val isMembuat: Boolean = false,
    val isMembatalkan: Boolean = false,
    /**
     * Jika ada, tampilkan langkah 2 (Drop-Off Pass) untuk tiket ini, real-time: QR selama MENUNGGU,
     * layar sukses setelah petugas mengonfirmasi, keterangan jika BATAL/KEDALUWARSA.
     */
    val tiketDitampilkan: TiketSetor? = null,
) {
    /** Dihitung sekali per state. */
    val estimasi: Long by lazy {
        kategori.sumOf { k -> (dipilih[k.id] ?: 0.0) * k.hargaPerKg }.roundToLong()
    }

    /** Item tiket sesuai urutan katalog. */
    val itemDipilih: List<ItemSetor> by lazy {
        kategori.mapNotNull { k ->
            dipilih[k.id]?.let { ItemSetor(kategoriId = k.id, perkiraanKg = it, satuan = k.satuan) }
        }
    }

    // Total kg dan liter dihitung terpisah karena satuannya berbeda.
    val totalKg: Double get() = totalSatuan(itemDipilih, SatuanSampah.KG)
    val totalLiter: Double get() = totalSatuan(itemDipilih, SatuanSampah.LITER)

    // Tombol aktif jika bank dan minimal satu kategori sudah dipilih.
    val bisaBuatTiket: Boolean
        get() = bankTerpilih != null && dipilih.isNotEmpty() && !isMembuat

    // Cari Bank Sampah dari id-nya.
    fun bankById(id: String): BankSampah? = bankList.firstOrNull { it.id == id }

    // Cari kategori dari id-nya.
    fun kategoriById(id: String): KategoriSampah? = kategori.firstOrNull { it.id == id }
}

/** Bagian layar tiket yang berasal dari database. */
private data class DataTiket(
    val bankList: List<BankSampah>,
    val bankTerpilih: BankSampah?,
    val kategori: List<KategoriSampah>,
    val tiketDitampilkan: TiketSetor?,
)

// Logika Setor Sampah: isi form, hitung estimasi, buat tiket, pantau sampai dikonfirmasi petugas.
@OptIn(ExperimentalCoroutinesApi::class)
class TiketSetorViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val tiketRepository: TiketRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Pilihan kategori & berat (bukan dari database). Isi awal dari Katalog jika ada. */
    private val lokal = MutableStateFlow(
        TiketSetorUiState(
            dipilih = Screen.TiketSetor.decodeItems(savedStateHandle[Screen.TiketSetor.ARG_ITEMS])
                .mapValues { it.value.coerceIn(LANGKAH_KG, MAKS_KG) },
        ),
    )

    /** Argumen opsional dari Peta/Katalog; berubah saat nasabah memilih bank lain. */
    private val bankDipilihId = MutableStateFlow<String?>(savedStateHandle[Screen.TiketSetor.ARG_BANK_SAMPAH_ID])
    private val muatUlang = MutableStateFlow(0)

    /**
     * Id tiket yang sedang ditampilkan. Diisi dari argumen navigasi, saat tiket dibuat, atau dari tiket
     * MENUNGGU terakhir; lalu dipantau sampai ditutup, agar status SELESAI bisa ditampilkan (tiket
     * aktif sendiri hilang begitu dikonfirmasi). Disimpan di SavedStateHandle agar selamat dari
     * process death.
     */
    private val tiketDipantauId: StateFlow<String?> =
        savedStateHandle.getStateFlow(Screen.TiketSetor.ARG_TIKET_ID, null)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Tiket real-time: begitu petugas mengonfirmasi, QR berganti layar sukses. */
    val uiState: StateFlow<UiState<TiketSetorUiState>> = combine(
        muatUlang.flatMapLatest { dataTiket().asUiState { it.bankList.isEmpty() } },
        lokal,
    ) { hasil, l ->
        hasil.map { d ->
            l.copy(
                bankList = d.bankList,
                bankTerpilih = d.bankTerpilih,
                kategori = d.kategori,
                tiketDitampilkan = d.tiketDitampilkan,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Gabungkan Bank Sampah, harga, dan tiket aktif. Harga mengikuti bank yang dipilih atau bank pada tiket.
    private fun dataTiket(): Flow<DataTiket> =
        authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
            val banks = bankSampahRepository.bankSampah()
            val tiket: Flow<TiketSetor?> = if (uid == null) flowOf(null) else tiketDitampilkan(uid)
            // Ada tiket aktif: tampilkan harga sesuai bank pada tiket.
            val terpilih = combine(banks, tiket, bankDipilihId) { list, t, id ->
                list.firstOrNull { it.id == (t?.bankSampahId ?: id) } ?: list.firstOrNull()
            }
            val kategori = terpilih.map { it?.id }.distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else kategoriRepository.kategori(id) }
            combine(banks, terpilih, kategori, tiket) { list, bank, k, t -> DataTiket(list, bank, k, t) }
        }

    // Tiket yang QR-nya sedang ditampilkan; null = tampilkan form.
    private fun tiketDitampilkan(uid: String): Flow<TiketSetor?> = tiketDipantauId.flatMapLatest { id ->
        if (id != null) {
            tiketRepository.tiket(uid, id)
        } else {
            // Belum ada tiket dipilih: tiket MENUNGGU terakhir (jika ada) dipantau mulai sekarang.
            tiketRepository.tiketAktif(uid).onEach { t -> if (t != null) pantau(t.id) }
        }
    }

    // Ganti tiket yang dipantau; null = tidak ada.
    private fun pantau(tiketId: String?) {
        savedStateHandle[Screen.TiketSetor.ARG_TIKET_ID] = tiketId
    }

    /**
     * Tutup tiket yang sudah selesai/batal/kedaluwarsa agar layar kembali ke form (atau ke tiket
     * MENUNGGU lain). Tiket MENUNGGU tetap dipantau.
     */
    fun tutupTiketSelesai() {
        val tiket = uiState.value.dataOrNull()?.tiketDitampilkan ?: return
        if (tiket.statusPada(LocalDateTime.now()) != StatusTiket.MENUNGGU) pantau(null)
    }

    // Ganti Bank Sampah tujuan; harga ikut berubah.
    fun pilihBank(bank: BankSampah) {
        bankDipilihId.value = bank.id
    }

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    /** Chip multi-pilih: pilih dengan jumlah awal 1 (kg atau liter), atau batalkan pilihan. */
    fun toggleKategori(kategoriId: String) = lokal.update { s ->
        val baru = if (kategoriId in s.dipilih) s.dipilih - kategoriId else s.dipilih + (kategoriId to BERAT_AWAL_KG)
        s.copy(dipilih = baru)
    }

    // Tombol +: tambah 0,5.
    fun tambah(kategoriId: String) = ubahBerat(kategoriId, +LANGKAH_KG)

    // Tombol −: kurang 0,5.
    fun kurangi(kategoriId: String) = ubahBerat(kategoriId, -LANGKAH_KG)

    // Simpan tiket ke database lalu tampilkan QR-nya.
    fun buatTiket() {
        // Dibaca langsung dari state lokal: uiState gabungan bisa belum diperbarui saat ketukan ganda.
        if (lokal.value.isMembuat) return
        val s = uiState.value.dataOrNull() ?: return
        val bank = s.bankTerpilih ?: return
        if (!s.bisaBuatTiket) return
        lokal.update { it.copy(isMembuat = true) }
        viewModelScope.launch {
            try {
                val nasabah = authRepository.currentUser.first()
                    ?: throw OperasiGagalException("Sesi berakhir, silakan masuk lagi")
                val tiket = tiketRepository.buatTiket(nasabah, bank.id, s.itemDipilih, s.kategori)
                pantau(tiket.id)
                lokal.update { it.copy(dipilih = emptyMap()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal membuat tiket: ${e.toPesanIndonesia()}")
            } finally {
                lokal.update { it.copy(isMembuat = false) }
            }
        }
    }

    // Batalkan tiket; QR tidak bisa dipindai lagi.
    fun batalkanTiket() {
        if (lokal.value.isMembatalkan) return
        val tiket = uiState.value.dataOrNull()?.tiketDitampilkan ?: return
        lokal.update { it.copy(isMembatalkan = true) }
        viewModelScope.launch {
            try {
                tiketRepository.batalkan(tiket.id)
                // Dibatalkan sendiri: langsung kembali ke form.
                pantau(null)
                _pesan.send("Tiket ${tiket.kodeQr} dibatalkan")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal membatalkan tiket: ${e.toPesanIndonesia()}")
            } finally {
                lokal.update { it.copy(isMembatalkan = false) }
            }
        }
    }

    // Ubah jumlah satu kategori dan jaga tetap di antara 0,5 dan 100.
    private fun ubahBerat(kategoriId: String, delta: Double) = lokal.update { s ->
        val sekarang = s.dipilih[kategoriId] ?: return@update s
        s.copy(dipilih = s.dipilih + (kategoriId to (sekarang + delta).coerceIn(LANGKAH_KG, MAKS_KG)))
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        const val MIN_KG = LANGKAH_KG
        const val MAX_KG = MAKS_KG

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                TiketSetorViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    tiketRepository = c.tiketRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
