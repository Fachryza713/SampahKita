package com.sampahkita.app.ui.rekap

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.TransaksiRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.domain.PeriodeRekap
import com.sampahkita.app.domain.RekapNasabah
import com.sampahkita.app.domain.RekapSetoran
import com.sampahkita.app.domain.hitungRekap
import com.sampahkita.app.domain.rekapPerNasabah
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Isi rekap untuk satu periode.
@Immutable
data class IsiRekap(
    val rekap: RekapSetoran,
    /** Hanya ditampilkan di layar petugas. */
    val nasabah: List<RekapNasabah>,
    val kategori: List<KategoriSampah>,
)

/** Periode dan isinya selalu berubah bersamaan, agar judul tidak pernah menampilkan data periode lain. */
@Immutable
data class RekapUiState(
    val pilihan: PilihanPeriode,
    val hariIni: LocalDate,
    val isi: UiState<IsiRekap> = UiState.Loading,
)

/**
 * Rekap untuk periode yang sedang dipilih. Periode diganti → listener [setoran] yang lama dilepas
 * dulu, baru yang baru dipasang; periode lain tidak pernah dimuat di latar belakang.
 *
 * @param sudahTampil true jika data periode itu sedang tampil (mis. kembali dari latar belakang):
 *   listener dipasang ulang tanpa skeleton.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun alurRekap(
    pilihan: Flow<PilihanPeriode>,
    setoran: (PeriodeRekap) -> Flow<List<Transaksi>>,
    kategori: Flow<List<KategoriSampah>>,
    sudahTampil: (PeriodeRekap) -> Boolean = { false },
    hariIni: () -> LocalDate,
): Flow<RekapUiState> = pilihan.flatMapLatest { p ->
    combine(setoran(p.aktif), kategori) { transaksi, k ->
        IsiRekap(hitungRekap(transaksi), rekapPerNasabah(transaksi), k)
    }
        .flowOn(Dispatchers.Default)
        .asUiState(kosong = { it.rekap.kosong })
        .onStart { if (!sudahTampil(p.aktif)) emit(UiState.Loading) }
        .map { RekapUiState(p, hariIni(), it) }
}

/**
 * Rekap setoran nasabah (semua Bank Sampah) atau petugas (satu unit), menurut [peran] layarnya.
 * Akun dengan peran lain tidak pernah memicu query.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RekapViewModel(
    private val peran: Role,
    authRepository: AuthRepository,
    kategoriRepository: KategoriRepository,
    private val transaksiRepository: TransaksiRepository,
    savedStateHandle: SavedStateHandle,
    private val hariIni: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val periode = PengaturPeriode(savedStateHandle, hariIni)
    private val muatUlang = MutableStateFlow(0)

    // Rekap real-time; dihitung ulang saat periode diganti atau ada setoran baru.
    val uiState: StateFlow<RekapUiState> = authRepository.currentUser
        .map { it?.takeIf { user -> user.role == peran }?.pemilikData() }
        .distinctUntilChanged()
        .flatMapLatest { pemilik ->
            if (pemilik == null) {
                emptyFlow() // Sesi belum diketahui atau peran lain: tetap skeleton.
            } else {
                alurRekap(
                    pilihan = combine(periode.pilihan, muatUlang) { p, _ -> p },
                    setoran = { p -> setoran(pemilik, p) },
                    kategori = kategoriRepository.kategori(null),
                    sudahTampil = ::sudahTampil,
                    hariIni = hariIni,
                )
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            RekapUiState(periode.pilihan.value, hariIni()),
        )

    // Benar jika periode ini sudah tampil, jadi tidak perlu skeleton lagi.
    private fun sudahTampil(p: PeriodeRekap): Boolean = uiState.value.let {
        it.pilihan.aktif == p && (it.isi is UiState.Success || it.isi is UiState.Empty)
    }

    /** Id nasabah, atau unit petugas ("" jika petugas belum punya unit). */
    private fun User.pemilikData(): String = if (peran == Role.PETUGAS) bankSampahId.orEmpty() else id

    // Ambil setoran sesuai peran: satu unit untuk petugas, milik sendiri untuk nasabah.
    private fun setoran(pemilik: String, p: PeriodeRekap): Flow<List<Transaksi>> = when {
        pemilik.isEmpty() -> flowOf(emptyList())
        peran == Role.PETUGAS -> transaksiRepository.setoranUnit(pemilik, p.mulai, p.selesai)
        else -> transaksiRepository.setoranNasabah(pemilik, p.mulai, p.selesai)
    }

    // Fungsi pemilih periode di bawah ini hanya meneruskan ke [PengaturPeriode].
    fun geserBulan(jumlah: Long) = periode.geserBulan(jumlah)

    fun pilihBulan(bulan: YearMonth) = periode.pilihBulan(bulan)

    fun pakaiBulanan() = periode.pakaiBulanan()

    fun pakaiRentangTersimpan(): Boolean = periode.pakaiRentangTersimpan()

    fun terapkanRentang(mulai: LocalDate, selesai: LocalDate) = periode.terapkanRentang(mulai, selesai)

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Factory: satu ViewModel untuk dua layar rekap; [peran] menentukan data nasabah atau unit petugas.
    companion object {
        fun factory(peran: Role): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                RekapViewModel(
                    peran = peran,
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    transaksiRepository = c.transaksiRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
