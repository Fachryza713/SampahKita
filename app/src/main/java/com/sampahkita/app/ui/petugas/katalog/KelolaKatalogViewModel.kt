package com.sampahkita.app.ui.petugas.katalog

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.tutupPada
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.map
import com.sampahkita.app.ui.common.toPesanIndonesia
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Batas harga supaya salah ketik (kelebihan nol) tidak tersimpan.
const val HARGA_MAKS: Long = 1_000_000

/** null jika valid; selain itu pesan error. */
fun validasiHarga(teks: String, satuan: SatuanSampah = SatuanSampah.KG): String? {
    val harga = teks.toLongOrNull()
    return when {
        harga == null || harga <= 0 -> "Harga harus lebih dari Rp0"
        harga > HARGA_MAKS -> "Harga maksimal ${formatHargaSatuan(HARGA_MAKS, satuan)}"
        else -> null
    }
}

// Semua yang ditampilkan halaman Kelola Katalog.
@Immutable
data class KelolaKatalogUiState(
    val unit: BankSampah? = null,
    /** Harga tersimpan saat ini. */
    val kategori: List<KategoriSampah> = emptyList(),
    /** Perubahan yang belum disimpan: kategoriId → harga baru. */
    val draft: Map<String, Long> = emptyMap(),
    /** Kategori yang sedang diedit di dialog. */
    val sedangDiedit: KategoriSampah? = null,
    val inputHarga: String = "",
    val isMenyimpan: Boolean = false,
    /** Hari ini menurut HP saat data terakhir diterima. */
    val hariIni: LocalDate = LocalDate.now(),
    /** Saklar "Tutup hari ini" sedang disimpan. */
    val isMengubahTutup: Boolean = false,
) {
    /** Saklar "Tutup hari ini" aktif untuk hari ini (otomatis mati esok hari). */
    val tutupHariIni: Boolean get() = unit?.tutupPada(hariIni) == true

    // Harga baru jika sudah diubah, selain itu harga tersimpan.
    fun hargaTampil(k: KategoriSampah): Long = draft[k.id] ?: k.hargaPerKg

    /** Hanya hitung perubahan yang benar-benar berbeda dari harga tersimpan. */
    val adaPerubahan: Boolean
        get() = kategori.any { k -> draft[k.id]?.let { it != k.hargaPerKg } == true }

    // Pesan error untuk harga yang sedang diketik; null jika valid.
    val errorInput: String? get() = validasiHarga(inputHarga, sedangDiedit?.satuan ?: SatuanSampah.KG)
}

// Logika Kelola Katalog: perubahan ditampung dulu sebagai draft, baru disimpan sekaligus.
@OptIn(ExperimentalCoroutinesApi::class)
class KelolaKatalogViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
) : ViewModel() {

    /** Draft harga dan dialog edit (bukan dari database). */
    private val lokal = MutableStateFlow(KelolaKatalogUiState())
    private val muatUlang = MutableStateFlow(0)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Harga unit petugas real-time. */
    val uiState: StateFlow<UiState<KelolaKatalogUiState>> = combine(
        muatUlang.flatMapLatest { dataUnit().asUiState { (_, kategori) -> kategori.isEmpty() } },
        lokal,
    ) { hasil, l ->
        hasil.map { (unit, kategori) -> l.copy(unit = unit, kategori = kategori, hariIni = LocalDate.now()) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // Pantau Bank Sampah milik petugas beserta harganya.
    private fun dataUnit(): Flow<Pair<BankSampah?, List<KategoriSampah>>> =
        authRepository.currentUser.map { it?.bankSampahId }.distinctUntilChanged().flatMapLatest { unitId ->
            if (unitId == null) {
                flow { throw OperasiGagalException("Akun petugas belum terhubung ke Bank Sampah (bankSampahId kosong).") }
            } else {
                combine(
                    bankSampahRepository.bankSampah().map { list -> list.firstOrNull { it.id == unitId } },
                    kategoriRepository.kategori(unitId),
                ) { unit, kategori -> unit to kategori }
            }
        }

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Buka dialog ubah harga.
    fun mulaiEdit(k: KategoriSampah) = lokal.update {
        it.copy(sedangDiedit = k, inputHarga = it.hargaTampil(k).toString())
    }

    // Harga diketik: hanya angka, tanpa nol di depan.
    fun onInputHarga(teks: String) = lokal.update {
        it.copy(inputHarga = teks.filter(Char::isDigit).trimStart('0').take(7))
    }

    // Tutup dialog tanpa mengubah harga.
    fun batalEdit() = lokal.update { it.copy(sedangDiedit = null, inputHarga = "") }

    // Simpan harga baru ke draft (belum ke database).
    fun terapkanEdit() = lokal.update { s ->
        val k = s.sedangDiedit ?: return@update s
        if (s.errorInput != null) return@update s
        s.copy(draft = s.draft + (k.id to s.inputHarga.toLong()), sedangDiedit = null, inputHarga = "")
    }

    /**
     * Saklar "Tutup hari ini": tersimpan dengan tanggal HP hari ini, jadi nasabah langsung melihat
     * bank ini "Tutup" dan besok otomatis kembali mengikuti jadwal.
     */
    fun aturTutupHariIni(tutup: Boolean) {
        if (lokal.value.isMengubahTutup) return
        val unit = uiState.value.dataOrNull()?.unit ?: return
        lokal.update { it.copy(isMengubahTutup = true) }
        viewModelScope.launch {
            try {
                bankSampahRepository.aturTutupHariIni(unit.id, tutup, LocalDate.now())
                _pesan.send(if (tutup) "${unit.nama} ditandai tutup hari ini" else "${unit.nama} kembali mengikuti jadwal")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal mengubah status buka: ${e.toPesanIndonesia()}")
            } finally {
                lokal.update { it.copy(isMengubahTutup = false) }
            }
        }
    }

    // Kirim semua harga yang berubah ke database; nasabah langsung melihat harga baru.
    fun simpan() {
        // Dibaca langsung dari state lokal: uiState gabungan bisa belum diperbarui saat ketukan ganda.
        if (lokal.value.isMenyimpan) return
        val s = uiState.value.dataOrNull() ?: return
        val unit = s.unit ?: return
        if (!s.adaPerubahan || s.isMenyimpan) return
        // Hanya harga yang benar-benar berubah.
        val berubah = s.draft.filter { (id, harga) -> s.kategori.firstOrNull { it.id == id }?.hargaPerKg != harga }
        lokal.update { it.copy(isMenyimpan = true) }
        viewModelScope.launch {
            try {
                kategoriRepository.simpanHarga(unit.id, berubah)
                lokal.update { it.copy(draft = emptyMap()) }
                _pesan.send("Harga hari ini disimpan")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pesan.send("Gagal menyimpan harga: ${e.toPesanIndonesia()}")
            } finally {
                lokal.update { it.copy(isMenyimpan = false) }
            }
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                KelolaKatalogViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                )
            }
        }
    }
}
