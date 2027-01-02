package com.sampahkita.app.ui.editprofil

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.foto.FotoTidakValidException
import com.sampahkita.app.data.foto.PESAN_FOTO_RUSAK
import com.sampahkita.app.data.foto.PengolahFoto
import com.sampahkita.app.data.koneksi.PESAN_BUTUH_KONEKSI
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.ui.register.StatusUsername
import com.sampahkita.app.ui.register.normalisasiNoHp
import com.sampahkita.app.ui.register.normalisasiUsername
import com.sampahkita.app.ui.register.validasiNama
import com.sampahkita.app.ui.register.validasiNoHp
import com.sampahkita.app.ui.register.validasiUsername
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PESAN_PROFIL_DIPERBARUI = "Profil berhasil diperbarui"
const val PESAN_FOTO_DIPERBARUI = "Foto profil diperbarui"
const val PESAN_FOTO_DIHAPUS = "Foto profil dihapus"

// Kolom yang bisa diubah di halaman ini.
enum class FieldEdit { NAMA, USERNAME, NO_HP }

// Semua yang ditampilkan halaman Edit Profil.
@Immutable
data class EditProfilUiState(
    /** Profil saat halaman dibuka; null selama belum terbaca. */
    val awal: User? = null,
    val nama: String = "",
    /** Persis seperti yang diketik (ditampilkan huruf kecil); pakai [usernameNormal] untuk logika. */
    val username: String = "",
    val noHp: String = "",
    /** Field yang sudah diubah; error hanya tampil untuk field ini. */
    val diubah: Set<FieldEdit> = emptySet(),
    val statusUsername: StatusUsername = StatusUsername.BelumDicek,
    val isLoading: Boolean = false,
    /** true setelah tersimpan → layar kembali ke Profil. */
    val tersimpan: Boolean = false,

    // ---- Foto profil (disimpan terpisah dari form, tanpa kembali ke Profil) ----
    /** Versi foto tersimpan saat ini (real-time); null = avatar inisial. */
    val fotoVersi: Long? = null,
    /** JPEG hasil olahan yang belum disimpan; ditampilkan sebagai pratinjau. */
    val pratinjauFoto: ByteArray? = null,
    /** Sedang decode + kompres foto pilihan. */
    val memprosesFoto: Boolean = false,
    /** Sedang upload atau menghapus foto di Firestore. */
    val mengunggahFoto: Boolean = false,
    val online: Boolean = true,
) {
    val sibukFoto: Boolean get() = memprosesFoto || mengunggahFoto

    /** Avatar bisa diketuk untuk memilih foto baru. */
    val bisaGantiFoto: Boolean get() = awal != null && !sibukFoto && !isLoading && !tersimpan

    val bisaSimpanFoto: Boolean get() = pratinjauFoto != null && !sibukFoto && online

    /** "Hapus Foto" hanya ada jika sudah punya foto; offline dinonaktifkan. */
    val punyaFoto: Boolean get() = fotoVersi != null
    val bisaHapusFoto: Boolean get() = punyaFoto && !sibukFoto && online

    val usernameNormal: String get() = normalisasiUsername(username)

    val usernameBerubah: Boolean get() = awal != null && usernameNormal != awal.username.lowercase()

    /** Username lama yang tidak diubah selalu dianggap valid. */
    fun validasi(field: FieldEdit): String? = when (field) {
        FieldEdit.NAMA -> validasiNama(nama)
        FieldEdit.USERNAME -> if (usernameBerubah) validasiUsername(usernameNormal) else null
        FieldEdit.NO_HP -> validasiNoHp(noHp)
    }

    // Error hanya tampil di kolom yang sudah diubah.
    fun errorUntuk(field: FieldEdit): String? = if (field in diubah) validasi(field) else null

    // Benar jika ada isi yang berbeda dari profil tersimpan; tombol Simpan baru aktif.
    val adaPerubahan: Boolean
        get() = awal != null &&
            (nama.trim() != awal.nama || usernameBerubah || normalisasiNoHp(noHp) != awal.noHp)

    val formValid: Boolean
        get() = FieldEdit.entries.all { validasi(it) == null } &&
            (!usernameBerubah || statusUsername == StatusUsername.Tersedia)

    val bisaSimpan: Boolean get() = adaPerubahan && formValid && !isLoading && !tersimpan && !mengunggahFoto

    /** Form yang belum disimpan atau foto pratinjau yang belum diunggah. */
    val adaYangBelumDisimpan: Boolean get() = (adaPerubahan && !tersimpan) || pratinjauFoto != null
}

// Logika Edit Profil: validasi, cek username, simpan profil, dan unggah foto.
@OptIn(FlowPreview::class)
class EditProfilViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val pengolahFoto: PengolahFoto,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfilUiState(online = statusKoneksi.online.value))
    val uiState: StateFlow<EditProfilUiState> = _uiState.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan error sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Username terakhir yang diketik; dicek setelah berhenti mengetik 500 ms. */
    private val usernameDiketik = MutableStateFlow("")

    init {
        viewModelScope.launch {
            // Isi form sekali; perubahan dokumen berikutnya (mis. saldo) tidak menimpa ketikan.
            val user = authRepository.currentUser.filterNotNull().first()
            _uiState.update { it.copy(awal = user, nama = user.nama, username = user.username, noHp = user.noHp) }
        }
        viewModelScope.launch {
            // Foto ikut real-time (mis. diganti dari HP lain), beda dengan isian form.
            authRepository.currentUser.map { it?.fotoVersi }.distinctUntilChanged()
                .collect { v -> _uiState.update { it.copy(fotoVersi = v) } }
        }
        viewModelScope.launch {
            statusKoneksi.online.collect { online -> _uiState.update { it.copy(online = online) } }
        }
        viewModelScope.launch {
            usernameDiketik.debounce(500).collectLatest { username ->
                val s = _uiState.value
                if (!s.usernameBerubah || validasiUsername(username) != null) return@collectLatest
                _uiState.update { it.copy(statusUsername = StatusUsername.Mengecek) }
                val status = authRepository.cekUsernameTersedia(username).fold(
                    onSuccess = { tersedia -> if (tersedia) StatusUsername.Tersedia else StatusUsername.Dipakai },
                    onFailure = { StatusUsername.GagalCek(it.toPesanIndonesia()) },
                )
                // Abaikan hasil jika username sudah diubah lagi.
                _uiState.update { if (it.usernameNormal == username) it.copy(statusUsername = status) else it }
            }
        }
    }

    // Dipanggil setiap kali nama diketik.
    fun onNamaChange(v: String) = _uiState.update { it.copy(nama = v, diubah = it.diubah + FieldEdit.NAMA) }

    /** Teks tidak diubah ke huruf kecil di sini (lihat RegisterViewModel.onUsernameChange). */
    fun onUsernameChange(v: String) {
        _uiState.update {
            it.copy(username = v, statusUsername = StatusUsername.BelumDicek, diubah = it.diubah + FieldEdit.USERNAME)
        }
        usernameDiketik.value = normalisasiUsername(v)
    }

    // Hanya menerima angka, +, spasi, dan strip.
    fun onNoHpChange(v: String) = _uiState.update {
        it.copy(noHp = v.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }, diubah = it.diubah + FieldEdit.NO_HP)
    }

    // Simpan perubahan profil ke database.
    fun simpan() {
        val s = _uiState.value
        val awal = s.awal ?: return
        if (!s.bisaSimpan) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                userRepository.ubahProfil(
                    uid = awal.id,
                    nama = s.nama.trim(),
                    noHp = normalisasiNoHp(s.noHp),
                    usernameBaru = s.usernameNormal.takeIf { s.usernameBerubah },
                )
                _uiState.update { it.copy(isLoading = false, tersimpan = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val pesan = e.toPesanIndonesia()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusUsername = if (pesan == PESAN_USERNAME_DIPAKAI) StatusUsername.Dipakai else it.statusUsername,
                    )
                }
                _pesan.send(pesan)
            }
        }
    }

    /** Foto dari Photo Picker / kamera: olah di background lalu tampilkan pratinjau (belum diunggah). */
    fun onFotoDipilih(uri: String) {
        if (_uiState.value.sibukFoto) return
        _uiState.update { it.copy(memprosesFoto = true) }
        viewModelScope.launch {
            try {
                val jpeg = pengolahFoto.olah(uri)
                _uiState.update { it.copy(memprosesFoto = false, pratinjauFoto = jpeg) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(memprosesFoto = false) }
                _pesan.send(if (e is FotoTidakValidException) e.message ?: PESAN_FOTO_RUSAK else PESAN_FOTO_RUSAK)
            }
        }
    }

    // Tutup pratinjau foto tanpa menyimpan (tidak bisa saat sedang mengunggah).
    fun batalFoto() = _uiState.update { if (it.mengunggahFoto) it else it.copy(pratinjauFoto = null) }

    // Unggah foto di pratinjau sebagai foto profil.
    fun simpanFoto() {
        val s = _uiState.value
        val awal = s.awal ?: return
        val jpeg = s.pratinjauFoto ?: return
        if (s.sibukFoto) return
        if (!s.online) {
            _pesan.trySend(PESAN_BUTUH_KONEKSI)
            return
        }
        ubahFoto(PESAN_FOTO_DIPERBARUI, sukses = { it.copy(pratinjauFoto = null) }) {
            userRepository.uploadFoto(awal.id, jpeg)
        }
    }

    /** Dipanggil setelah dialog konfirmasi. */
    fun hapusFoto() {
        val s = _uiState.value
        val awal = s.awal ?: return
        if (!s.punyaFoto || s.sibukFoto) return
        if (!s.online) {
            _pesan.trySend(PESAN_BUTUH_KONEKSI)
            return
        }
        ubahFoto(PESAN_FOTO_DIHAPUS) { userRepository.hapusFoto(awal.id) }
    }

    // Langkah bersama simpan dan hapus foto: tandai sedang proses, jalankan [aksi], lalu tampilkan hasilnya.
    private fun ubahFoto(
        pesanSukses: String,
        sukses: (EditProfilUiState) -> EditProfilUiState = { it },
        aksi: suspend () -> Unit,
    ) {
        _uiState.update { it.copy(mengunggahFoto = true) }
        viewModelScope.launch {
            val pesan = try {
                aksi()
                _uiState.update { sukses(it.copy(mengunggahFoto = false)) }
                pesanSukses
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(mengunggahFoto = false) }
                e.toPesanIndonesia()
            }
            _pesan.send(pesan)
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                EditProfilViewModel(c.authRepository, c.userRepository, c.pengolahFoto, c.statusKoneksi)
            }
        }
    }
}
