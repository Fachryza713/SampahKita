package com.sampahkita.app.ui.peta

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.lokasi.jarakKm
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.rute.ModeRute
import com.sampahkita.app.data.rute.Rute
import com.sampahkita.app.data.rute.RuteRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.domain.StatusOperasional
import com.sampahkita.app.domain.statusOperasional
import com.sampahkita.app.domain.tickerMenit
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.asUiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.map
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Bank Sampah beserta status buka/tutup pada menit ini. */
@Immutable
data class BankSampahItem(val bank: BankSampah, val status: StatusOperasional)

/** Panel rute di atas peta. Selama [memuat], [garis] masih null. */
@Immutable
data class PanelRute(
    val bankId: String,
    val namaBank: String,
    val mode: ModeRute,
    val memuat: Boolean,
    val garis: GarisRute? = null,
    val jarakKm: Double? = null,
    /** Perkiraan waktu tempuh; null untuk garis lurus cadangan. */
    val menit: Int? = null,
)

/** Alasan lokasi HP belum bisa dipakai (rute, tombol "Lokasi saya"). */
enum class KendalaLokasi { TANPA_IZIN, LOKASI_MATI, BELUM_ADA }

// Semua yang ditampilkan halaman Peta.
@Immutable
data class PetaUiState(
    val query: String = "",
    /** Urutkan dari yang terdekat (jika mati, atau lokasi HP belum ada: urut nama A–Z). */
    val filterTerdekat: Boolean = true,
    val filterBukaSekarang: Boolean = false,
    val semua: List<BankSampahItem> = emptyList(),
    /** Marker yang disorot: kartu/marker yang terakhir diketuk, atau tujuan rute. */
    val terpilihId: String? = null,
    /** Bottom sheet detail [terpilihId] sedang terbuka. */
    val detailTerbuka: Boolean = false,
    /** Hari ini menurut HP, untuk menebalkan baris jadwal. */
    val hariIni: HariOperasional = HariOperasional.SENIN,
    /** Lokasi HP (titik biru); null jika izin ditolak atau lokasi belum ada. */
    val lokasiSaya: Koordinat? = null,
    val rute: PanelRute? = null,
    /** Kartu rute di atas peta diringkas (hanya chip mode). Kembali penuh setiap rute baru diminta. */
    val kartuRuteRingkas: Boolean = false,
) {
    /** Daftar setelah pencarian dan filter diterapkan (dihitung sekali per state). */
    val hasil: List<BankSampahItem> by lazy {
        val q = query.trim()
        semua
            .filter { q.isEmpty() || it.bank.nama.contains(q, true) || it.bank.alamat.contains(q, true) }
            .filter { !filterBukaSekarang || it.status.isBuka }
            .let { list ->
                // Tanpa lokasi HP semua jarak null → tetap urut nama.
                if (filterTerdekat) {
                    list.sortedWith(compareBy(nullsLast()) { item: BankSampahItem -> item.bank.jarakKm }.thenBy { it.bank.nama })
                } else {
                    list.sortedBy { it.bank.nama }
                }
            }
    }

    /** Semua Bank Sampah selalu tampil di peta; pencarian hanya menyaring daftar. */
    val penanda: List<PenandaBank> by lazy { semua.map { PenandaBank(it.bank.id, it.bank.lat, it.bank.lng) } }

    // Data lengkap Bank Sampah yang sedang disorot.
    val terpilih: BankSampahItem? get() = semua.firstOrNull { it.bank.id == terpilihId }
}

/** Lokasi HP boleh bergeser sejauh ini sebelum rute di cache dianggap usang (hanya saat diketuk ulang). */
private const val BATAS_GESER_CACHE_KM = 0.5

// Logika Peta: pencarian, filter, lokasi HP, dan rute.
@OptIn(ExperimentalCoroutinesApi::class)
class PetaViewModel(
    private val bankSampahRepository: BankSampahRepository,
    private val lokasiProvider: LokasiProvider,
    private val ruteRepository: RuteRepository,
) : ViewModel() {

    /** Pencarian, filter, pilihan, dan rute (bukan dari database). */
    private val lokal = MutableStateFlow(PetaUiState())
    private val muatUlang = MutableStateFlow(0)

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan Snackbar sekali tampil. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Izin lokasi cukup diminta otomatis sekali selama layar ini hidup. */
    var sudahMintaIzinLokasi = false
        private set

    /** Status buka dihitung ulang setiap pergantian menit (ticker) tanpa perlu refresh. */
    val uiState: StateFlow<UiState<PetaUiState>> = combine(
        muatUlang.flatMapLatest { bankSampahRepository.bankSampah().asUiState { it.isEmpty() } },
        tickerMenit(),
        lokasiProvider.lokasi,
        lokal,
    ) { hasil, sekarang, posisi, l ->
        hasil.map { banks ->
            l.copy(
                semua = banks.map { BankSampahItem(it, statusOperasional(it, sekarang)) },
                hariIni = HariOperasional.dari(sekarang.dayOfWeek),
                lokasiSaya = posisi,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    // ---------- Lokasi ----------

    // Pemantauan lokasi yang sedang berjalan.
    private var jobPantau: Job? = null

    // Benar jika izin lokasi sudah diberikan.
    fun izinLokasiDiberikan(): Boolean = lokasiProvider.izinDiberikan()

    // Supaya penjelasan izin tidak muncul berulang kali.
    fun tandaiSudahMintaIzin() {
        sudahMintaIzinLokasi = true
    }

    /** Ambil lokasi terbaru; daftar ikut diurutkan ulang dari yang terdekat. */
    fun perbaruiLokasi() = lokasiProvider.perbarui()

    /** Titik biru dan jarak mengikuti lokasi HP selama layar terlihat (dipanggil saat onStart). */
    fun mulaiPantauLokasi() {
        if (jobPantau?.isActive == true || !lokasiProvider.izinDiberikan()) return
        jobPantau = viewModelScope.launch { lokasiProvider.pantau().collect {} }
    }

    /** Dipanggil saat onStop agar GPS tidak menyala di latar. */
    fun berhentiPantauLokasi() {
        jobPantau?.cancel()
        jobPantau = null
    }

    /** null jika lokasi HP sudah ada; selain itu apa yang perlu dilakukan pengguna dulu. */
    fun kendalaLokasi(): KendalaLokasi? = when {
        !lokasiProvider.izinDiberikan() -> KendalaLokasi.TANPA_IZIN
        lokasiProvider.lokasi.value != null -> null
        !lokasiProvider.lokasiHpAktif() -> KendalaLokasi.LOKASI_MATI
        else -> {
            lokasiProvider.perbarui()
            KendalaLokasi.BELUM_ADA
        }
    }

    // Lokasi HP terakhir; null jika belum ada.
    fun lokasiSaya(): Koordinat? = lokasiProvider.lokasi.value

    // ---------- Daftar & pilihan ----------

    // Tombol "Coba lagi": ulangi pengambilan data dari awal.
    fun cobaLagi() = muatUlang.update { it + 1 }

    // Teks pencarian diketik.
    fun onQueryChange(query: String) = lokal.update { it.copy(query = query) }

    // Filter "Terdekat": urut jarak atau urut nama.
    fun toggleTerdekat() = lokal.update { it.copy(filterTerdekat = !it.filterTerdekat) }

    // Filter "Buka Sekarang".
    fun toggleBukaSekarang() = lokal.update { it.copy(filterBukaSekarang = !it.filterBukaSekarang) }

    /** Tombol di hasil kosong: kosongkan pencarian dan filter "Buka Sekarang". */
    fun hapusPencarian() = lokal.update { it.copy(query = "", filterBukaSekarang = false) }

    /** Kartu atau marker diketuk: sorot marker dan buka detail. */
    fun pilih(bankId: String) = lokal.update { it.copy(terpilihId = bankId, detailTerbuka = true) }

    /** Bottom sheet ditutup; marker tetap disorot. */
    fun tutupDetail() = lokal.update { it.copy(detailTerbuka = false) }

    /** Marker yang sedang disorot, dibaca langsung (tanpa menunggu [uiState] diperbarui). */
    val terpilihId: String? get() = lokal.value.terpilihId

    /** Sorot marker tanpa membuka detail (halaman kartu ringkas berganti / marker diketuk). */
    fun sorot(bankId: String) = lokal.update { it.copy(terpilihId = bankId) }

    /** Kartu rute di atas peta: ringkas (hanya chip mode) atau penuh. */
    fun aturKartuRuteRingkas(ringkas: Boolean) = lokal.update { it.copy(kartuRuteRingkas = ringkas) }

    // ---------- Rute ----------

    // Penanda rute di cache: Bank Sampah mana dan naik apa.
    private data class KunciRute(val bankId: String, val mode: ModeRute)
    // Rute yang disimpan beserta titik berangkatnya.
    private class RuteTersimpan(val asal: Koordinat, val rute: Rute)

    /** Rute terakhir per bank + mode, agar ketukan ulang tidak meminta ke server lagi. */
    private val cacheRute = HashMap<KunciRute, RuteTersimpan>()
    // Permintaan rute yang sedang berjalan.
    private var jobRute: Job? = null

    /** Mode rute yang terakhir diminta; dipakai tombol "Petunjuk arah" (awal: Motor). */
    var modeRuteTerakhir: ModeRute = ModeRute.MOTOR
        private set

    /**
     * "Petunjuk Arah" / ganti mode. Paling banyak satu permintaan per ketukan, tidak pernah otomatis;
     * selama satu permintaan berjalan, ketukan lain diabaikan.
     * @return kendala lokasi jika rute belum bisa diminta (pemanggil meminta izin / menyalakan GPS).
     */
    fun mintaRute(bankId: String, mode: ModeRute): KendalaLokasi? {
        kendalaLokasi()?.let { return it }
        val asal = lokasiProvider.lokasi.value ?: return KendalaLokasi.BELUM_ADA
        if (lokal.value.rute?.memuat == true) return null
        val bank = uiState.value.dataOrNull()?.semua?.firstOrNull { it.bank.id == bankId }?.bank ?: return null
        val kunci = KunciRute(bankId, mode)
        val tersimpan = cacheRute[kunci]?.takeIf { jarakKm(it.asal, asal.lat, asal.lng) <= BATAS_GESER_CACHE_KM }

        modeRuteTerakhir = mode
        lokal.update {
            it.copy(
                terpilihId = bankId,
                detailTerbuka = false,
                rute = PanelRute(bankId = bankId, namaBank = bank.nama, mode = mode, memuat = tersimpan == null),
                kartuRuteRingkas = false,
            )
        }
        if (tersimpan != null) {
            tampilkanRute(kunci, tersimpan.rute)
            return null
        }
        jobRute = viewModelScope.launch {
            try {
                val rute = ruteRepository.rute(asal, Koordinat(bank.lat, bank.lng), mode)
                cacheRute[kunci] = RuteTersimpan(asal, rute)
                tampilkanRute(kunci, rute)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Rute gagal dimuat", e)
                // Cadangan: garis lurus putus-putus dari lokasi HP ke Bank Sampah.
                ubahPanel(kunci) {
                    it.copy(
                        memuat = false,
                        garis = GarisRute(listOf(asal, Koordinat(bank.lat, bank.lng)), cadangan = true),
                        jarakKm = jarakKm(asal, bank.lat, bank.lng),
                        menit = null,
                    )
                }
                _pesan.send("Rute tidak bisa dimuat")
            }
        }
        return null
    }

    /** Ganti Motor / Jalan kaki untuk rute yang sedang tampil. */
    fun gantiModeRute(mode: ModeRute): KendalaLokasi? {
        val rute = lokal.value.rute ?: return null
        if (rute.mode == mode || rute.memuat) return null
        return mintaRute(rute.bankId, mode)
    }

    // Hapus rute dari peta dan batalkan permintaan yang masih berjalan.
    fun tutupRute() {
        jobRute?.cancel()
        lokal.update { it.copy(rute = null) }
    }

    // Isi panel dengan garis, jarak (km), dan waktu tempuh (dibulatkan ke atas, minimal 1 menit).
    private fun tampilkanRute(kunci: KunciRute, rute: Rute) = ubahPanel(kunci) {
        it.copy(
            memuat = false,
            garis = GarisRute(rute.titik, cadangan = false),
            jarakKm = rute.jarakMeter / 1_000.0,
            menit = ceil(rute.durasiDetik / 60.0).toInt().coerceAtLeast(1),
        )
    }

    /** Ubah panel hanya jika masih untuk permintaan yang sama (belum ditutup / diganti). */
    private fun ubahPanel(kunci: KunciRute, ubah: (PanelRute) -> PanelRute) = lokal.update { s ->
        val panel = s.rute
        if (panel != null && panel.bankId == kunci.bankId && panel.mode == kunci.mode) s.copy(rute = ubah(panel)) else s
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        private const val TAG = "PetaViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PetaViewModel(
                    bankSampahRepository = c.bankSampahRepository,
                    lokasiProvider = c.lokasiProvider,
                    ruteRepository = c.ruteRepository,
                )
            }
        }
    }
}
