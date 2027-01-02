package com.sampahkita.app.ui.petugas.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.koneksi.PESAN_BUTUH_KONEKSI
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.KategoriRepository
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.formatAngkaJumlah
import com.sampahkita.app.ui.common.formatTanggal
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.util.TiketQr
import com.sampahkita.app.util.bacaIsiQr
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Batas per kategori; angkanya sama untuk kg maupun liter. */
const val MAKS_BERAT_KG = 100.0

const val PESAN_QR_BUKAN_TIKET = "QR ini bukan tiket SampahKita"
const val PESAN_QR_TIDAK_COCOK = "QR tiket tidak valid: kode tidak cocok dengan data tiket."

/** QR asing: pemindaian dilanjutkan setelah jeda ini. */
const val JEDA_QR_ASING_MS = 2_000L

private val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/**
 * Periksa apakah tiket boleh diproses di unit ini.
 * @return null jika boleh; selain itu pesan error yang jelas.
 */
fun periksaTiket(
    tiket: TiketSetor?,
    kode: String,
    unitBankId: String?,
    namaBankTiket: String?,
    sekarang: LocalDateTime,
): String? = when {
    tiket == null -> "Tiket dengan kode $kode tidak ditemukan. Periksa kembali kodenya."
    tiket.status == StatusTiket.SELESAI -> "Tiket ${tiket.kodeQr} sudah dipakai — setoran sudah dikonfirmasi sebelumnya."
    tiket.status == StatusTiket.BATAL -> "Tiket ${tiket.kodeQr} sudah dibatalkan oleh nasabah."
    tiket.status == StatusTiket.KEDALUWARSA || sudahLewat(tiket.berlakuSampai, sekarang) ->
        "Tiket ${tiket.kodeQr} sudah kedaluwarsa (berlaku s.d. ${formatTanggal(tiket.berlakuSampai)})."
    unitBankId != null && tiket.bankSampahId != unitBankId ->
        "Tiket ini untuk ${namaBankTiket ?: "Bank Sampah lain"}, bukan unit Anda."
    else -> null
}

// Benar jika masa berlaku tiket sudah habis.
private fun sudahLewat(berlakuSampai: String, sekarang: LocalDateTime): Boolean =
    runCatching { sekarang.isAfter(LocalDateTime.parse(berlakuSampai, FORMAT_WAKTU)) }.getOrDefault(false)

/** "1,5" / "1.5" → 1.5; null jika kosong/tidak valid/di luar (0, 100]. */
fun parseBerat(teks: String): Double? =
    teks.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it <= MAKS_BERAT_KG }

/** Contoh "Jumlah harus lebih dari 0 dan maksimal 100 kg atau 100 L.", sesuai satuan input yang salah. */
fun pesanJumlahTidakValid(satuan: List<SatuanSampah>): String =
    "Jumlah harus lebih dari 0 dan maksimal " +
        satuan.distinct().sorted().joinToString(" atau ") { "${formatAngkaJumlah(MAKS_BERAT_KG)} ${it.label}" } + "."

// Tahap halaman scan: kosong, gagal, tiket ditemukan, atau setoran sukses.
@Immutable
sealed interface HasilScan {
    // Belum ada tiket yang dipindai.
    data object Kosong : HasilScan
    /** [bisaDicobaLagi]: gagal karena jaringan/server (bukan aturan tiket), tampilkan "Coba lagi". */
    data class Gagal(val pesan: String, val bisaDicobaLagi: Boolean = false) : HasilScan
    // Tiket valid: tampilkan formulir timbangan.
    data class Ditemukan(
        val tiket: TiketSetor,
        val namaNasabah: String,
        /** Harga hari ini di unit (sesuai bank tiket). */
        val kategori: List<KategoriSampah>,
    ) : HasilScan
    // Setoran tersimpan: tampilkan ringkasan.
    data class Sukses(
        val kode: String,
        val namaNasabah: String,
        val totalKg: Double,
        val totalLiter: Double,
        val nominal: Long,
    ) : HasilScan
}

// Semua yang ditampilkan halaman Scan.
@Immutable
data class ScanUiState(
    val kodeInput: String = "",
    val isMencari: Boolean = false,
    val hasil: HasilScan = HasilScan.Kosong,
    /** kategoriId → teks jumlah aktual (dalam satuan item) yang diketik petugas. */
    val beratInput: Map<String, String> = emptyMap(),
    val isMenyimpan: Boolean = false,
    /** Offline: konfirmasi setoran (mengubah saldo) dinonaktifkan. */
    val online: Boolean = true,
    /** fotoVersi nasabah pemilik tiket yang ditemukan; null = avatar inisial. */
    val fotoVersiNasabah: Long? = null,
    /**
     * Analisis kamera dihentikan setelah QR terbaca, agar QR yang sama tidak diproses berkali-kali.
     * Dilanjutkan lewat "Scan berikutnya" ([ScanViewModel.reset]) atau 2 detik setelah QR asing.
     */
    val jedaKamera: Boolean = false,
) {
    /** Kamera tampil selama formulir timbangan / layar sukses belum terbuka. */
    val tampilKamera: Boolean get() = hasil !is HasilScan.Ditemukan && hasil !is HasilScan.Sukses

    /** Kamera sedang menganalisis frame (mencari QR). */
    val kameraAktif: Boolean get() = tampilKamera && !jedaKamera && !isMencari

    // Tiket yang sedang ditimbang; null di tahap lain.
    private val ditemukan get() = hasil as? HasilScan.Ditemukan

    /** kategoriId → berat aktual valid (null jika ada input tidak valid). Dihitung sekali per state. */
    val beratValid: Map<String, Double>? by lazy {
        val t = ditemukan?.tiket ?: return@lazy null
        val hasil = t.items.associate { it.kategoriId to parseBerat(beratInput[it.kategoriId].orEmpty()) }
        if (hasil.values.all { it != null }) hasil.mapValues { it.value!! } else null
    }

    /** Satuan item yang inputnya belum valid, untuk pesan error. */
    val satuanTidakValid: List<SatuanSampah> by lazy {
        ditemukan?.tiket?.items.orEmpty()
            .filter { parseBerat(beratInput[it.kategoriId].orEmpty()) == null }
            .map { it.satuan }
    }

    /** Dihitung sekali per state. */
    val total: Long by lazy {
        val d = ditemukan ?: return@lazy 0L
        d.tiket.items.sumOf { item ->
            val jumlah = parseBerat(beratInput[item.kategoriId].orEmpty()) ?: 0.0
            val harga = d.kategori.firstOrNull { it.id == item.kategoriId }?.hargaPerKg ?: 0
            jumlah * harga
        }.roundToLong()
    }

    // Tombol konfirmasi aktif jika semua berat valid, tidak sedang menyimpan, dan online.
    val bisaKonfirmasi: Boolean get() = beratValid != null && !isMenyimpan && online
}

// Logika Scan: baca QR, cek tiket, hitung total, lalu konfirmasi setoran.
class ScanViewModel(
    private val authRepository: AuthRepository,
    private val kategoriRepository: KategoriRepository,
    private val bankSampahRepository: BankSampahRepository,
    private val tiketRepository: TiketRepository,
    private val userRepository: UserRepository,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    /** Memantau foto profil nasabah tiket yang sedang ditampilkan. */
    private var jobFotoNasabah: Job? = null

    /** Menunggu 2 detik setelah QR asing sebelum kamera memindai lagi. */
    private var jobJeda: Job? = null

    /** QR terakhir yang valid, untuk "Coba lagi" saat pencarian gagal karena jaringan. */
    private var qrTerakhir: TiketQr? = null

    private val _pesan = Channel<String>(Channel.CONFLATED)
    /** Pesan sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    private val _uiState = MutableStateFlow(ScanUiState(online = statusKoneksi.online.value))
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    // Ikuti status internet; saat offline tombol konfirmasi dimatikan.
    init {
        viewModelScope.launch {
            statusKoneksi.online.collect { online -> _uiState.update { it.copy(online = online) } }
        }
    }

    // Kode manual diketik: otomatis huruf besar, maksimal 24 karakter.
    fun onKodeChange(teks: String) = _uiState.update { it.copy(kodeInput = teks.uppercase().take(24)) }

    /** Input kode manual. */
    fun cari() {
        val kode = _uiState.value.kodeInput.trim()
        if (kode.isEmpty()) {
            _uiState.update { it.copy(hasil = HasilScan.Gagal("Masukkan kode tiket terlebih dahulu.")) }
            return
        }
        if (_uiState.value.isMencari) return
        qrTerakhir = null
        proses(kode) { tiketRepository.cariByKode(kode) }
    }

    /**
     * Teks QR dari kamera. Bukan QR SampahKita: Snackbar lalu lanjut memindai setelah 2 detik.
     * QR tiket: kamera dijeda, tiket dicari lewat id-nya, lalu sama seperti input manual.
     * @return true jika QR tiket SampahKita (layar memberi getar singkat).
     */
    fun onQrTerbaca(teks: String): Boolean {
        if (!_uiState.value.kameraAktif) return false
        val qr = bacaIsiQr(teks)
        jobJeda?.cancel()
        if (qr == null) {
            _uiState.update { it.copy(jedaKamera = true) }
            _pesan.trySend(PESAN_QR_BUKAN_TIKET)
            jobJeda = viewModelScope.launch {
                delay(JEDA_QR_ASING_MS)
                _uiState.update { it.copy(jedaKamera = false) }
            }
            return false
        }
        qrTerakhir = qr
        _uiState.update { it.copy(jedaKamera = true, kodeInput = qr.kode) }
        proses(qr.kode) { cariDariQr(qr) }
        return true
    }

    /** Ulangi pencarian terakhir (QR atau kode manual) setelah gagal karena jaringan. */
    fun cobaLagi() {
        val qr = qrTerakhir
        if (qr == null) {
            cari()
        } else if (!_uiState.value.isMencari) {
            proses(qr.kode) { cariDariQr(qr) }
        }
    }

    /** Tiket dari id di QR; kode di QR harus sama dengan kode di dokumen. */
    private suspend fun cariDariQr(qr: TiketQr): TiketSetor? {
        val tiket = tiketRepository.cariById(qr.tiketId) ?: return null
        if (!tiket.kodeQr.equals(qr.kode, ignoreCase = true)) throw OperasiGagalException(PESAN_QR_TIDAK_COCOK)
        return tiket
    }

    /** Ambil tiket lalu periksa dengan [periksaTiket]; hasilnya formulir timbangan atau pesan penolakan. */
    private fun proses(kode: String, ambil: suspend () -> TiketSetor?) {
        jobFotoNasabah?.cancel()
        _uiState.update { it.copy(isMencari = true, fotoVersiNasabah = null) }
        viewModelScope.launch {
            val hasil = try {
                val petugas = authRepository.currentUser.first()
                val tiket = ambil()
                val banks = bankSampahRepository.bankSampah().first()
                val error = periksaTiket(
                    tiket = tiket,
                    kode = kode,
                    unitBankId = petugas?.bankSampahId,
                    namaBankTiket = banks.firstOrNull { it.id == tiket?.bankSampahId }?.nama,
                    sekarang = LocalDateTime.now(),
                )
                if (tiket == null && !statusKoneksi.online.value) {
                    // Offline hanya cache yang dicari: tiket baru dari HP nasabah belum ada di sana.
                    HasilScan.Gagal("$PESAN_BUTUH_KONEKSI untuk mencari tiket ini.", bisaDicobaLagi = true)
                } else if (tiket == null || error != null) {
                    HasilScan.Gagal(error.orEmpty())
                } else {
                    // Harga hari ini di unit tiket, untuk pratinjau total.
                    val kategori = kategoriRepository.kategori(tiket.bankSampahId).first()
                    HasilScan.Ditemukan(tiket, tiket.nasabahNama.ifBlank { "Nasabah" }, kategori)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HasilScan.Gagal(e.toPesanIndonesia(), bisaDicobaLagi = e !is OperasiGagalException)
            }
            _uiState.update {
                it.copy(
                    isMencari = false,
                    hasil = hasil,
                    // Isi awal dengan perkiraan berat; petugas mengganti dengan hasil timbangan.
                    beratInput = (hasil as? HasilScan.Ditemukan)?.tiket?.items
                        ?.associate { i -> i.kategoriId to formatAngkaJumlah(i.perkiraanKg) }
                        .orEmpty(),
                )
            }
            (hasil as? HasilScan.Ditemukan)?.let { pantauFotoNasabah(it.tiket.nasabahId) }
        }
    }

    /** Tidak menunda hasil pencarian: avatar inisial dulu, foto menyusul begitu fotoVersi terbaca. */
    private fun pantauFotoNasabah(nasabahId: String) {
        jobFotoNasabah?.cancel()
        jobFotoNasabah = viewModelScope.launch {
            userRepository.user(nasabahId)
                .map { it?.fotoVersi }
                .distinctUntilChanged()
                .catch { emit(null) }
                .collect { v -> _uiState.update { it.copy(fotoVersiNasabah = v) } }
        }
    }

    // Berat diketik: hanya angka, koma, dan titik.
    fun onBeratChange(kategoriId: String, teks: String) = _uiState.update {
        val bersih = teks.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5)
        it.copy(beratInput = it.beratInput + (kategoriId to bersih))
    }

    // Simpan setoran: saldo nasabah bertambah dan tiket menjadi SELESAI.
    fun konfirmasiSetoran() {
        val s = _uiState.value
        val d = s.hasil as? HasilScan.Ditemukan ?: return
        val berat = s.beratValid ?: return
        // Offline: transaksi saldo jangan sampai menggantung (tombol juga dinonaktifkan).
        if (s.isMenyimpan || !statusKoneksi.online.value) return
        _uiState.update { it.copy(isMenyimpan = true) }
        viewModelScope.launch {
            val hasil = try {
                val petugas = authRepository.currentUser.first()
                    ?: throw OperasiGagalException("Sesi berakhir, silakan masuk lagi")
                // Satu transaksi Firestore: cek status tiket, tambah saldo, catat transaksi & notifikasi.
                // Jika petugas lain lebih dulu, gagal dengan "Tiket sudah dipakai".
                val setoran = tiketRepository.konfirmasiSetoran(d.tiket.id, berat, petugas)
                HasilScan.Sukses(
                    kode = setoran.kode,
                    namaNasabah = setoran.namaNasabah,
                    totalKg = setoran.totalKg,
                    totalLiter = setoran.totalLiter,
                    nominal = setoran.total,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HasilScan.Gagal(e.toPesanIndonesia(), bisaDicobaLagi = e !is OperasiGagalException)
            }
            _uiState.update { it.copy(isMenyimpan = false, hasil = hasil) }
        }
    }

    /** Kembali ke kondisi awal untuk memindai tiket berikutnya; kamera aktif lagi. */
    fun reset() {
        jobFotoNasabah?.cancel()
        jobJeda?.cancel()
        qrTerakhir = null
        _uiState.update { ScanUiState(online = it.online) }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ScanViewModel(
                    authRepository = c.authRepository,
                    kategoriRepository = c.kategoriRepository,
                    bankSampahRepository = c.bankSampahRepository,
                    tiketRepository = c.tiketRepository,
                    userRepository = c.userRepository,
                    statusKoneksi = c.statusKoneksi,
                )
            }
        }
    }
}
