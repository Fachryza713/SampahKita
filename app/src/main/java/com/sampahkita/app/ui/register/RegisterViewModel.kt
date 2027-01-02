package com.sampahkita.app.ui.register

import android.app.Activity
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.LoginGoogleDibatalkan
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.PESAN_TANPA_KONEKSI
import com.sampahkita.app.ui.common.toPesanIndonesia
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Kolom di form Daftar.
enum class FieldDaftar { NAMA, USERNAME, EMAIL, NO_HP, PASSWORD, KONFIRMASI }

// Hasil pengecekan apakah username masih tersedia.
@Immutable
sealed interface StatusUsername {
    /** Belum dicek (kosong, format salah, atau sedang diketik). */
    data object BelumDicek : StatusUsername
    // Sedang bertanya ke database.
    data object Mengecek : StatusUsername
    // Boleh dipakai.
    data object Tersedia : StatusUsername
    // Sudah dipakai akun lain.
    data object Dipakai : StatusUsername
    // Tidak bisa dicek, mis. karena offline.
    data class GagalCek(val pesan: String) : StatusUsername
}

// Semua yang ditampilkan halaman Daftar.
@Immutable
data class RegisterUiState(
    val nama: String = "",
    /** Persis seperti yang diketik (ditampilkan huruf kecil); pakai [usernameNormal] untuk logika. */
    val username: String = "",
    val email: String = "",
    val noHp: String = "",
    val password: String = "",
    val konfirmasi: String = "",
    val passwordTerlihat: Boolean = false,
    val setuju: Boolean = false,
    /** Field yang sudah disentuh; error hanya tampil untuk field ini. */
    val disentuh: Set<FieldDaftar> = emptySet(),
    val statusUsername: StatusUsername = StatusUsername.BelumDicek,
    val isLoading: Boolean = false,
    /** Error dari server (email terdaftar, offline, dll.). */
    val error: String? = null,
    /** Terisi setelah akun berhasil dibuat → tampilkan dialog. */
    val berhasil: User? = null,
    /** Proses tombol "Daftar dengan Google". */
    val sedangGoogle: Boolean = false,
    /** Terisi setelah masuk dengan Google → beranda atau Lengkapi Profil. */
    val hasilGoogle: HasilGoogle? = null,
) {
    // Cek satu kolom; null berarti valid.
    fun validasi(field: FieldDaftar): String? = when (field) {
        FieldDaftar.NAMA -> validasiNama(nama)
        FieldDaftar.USERNAME -> validasiUsername(usernameNormal)
        FieldDaftar.EMAIL -> validasiEmail(email)
        FieldDaftar.NO_HP -> validasiNoHp(noHp)
        FieldDaftar.PASSWORD -> validasiPassword(password)
        FieldDaftar.KONFIRMASI -> validasiKonfirmasi(password, konfirmasi)
    }

    /** Error yang ditampilkan di bawah field (hanya setelah disentuh). */
    fun errorUntuk(field: FieldDaftar): String? = if (field in disentuh) validasi(field) else null

    // Username yang dikirim ke database: huruf kecil, tanpa spasi di ujung.
    val usernameNormal: String get() = normalisasiUsername(username)

    // Dipakai batang kekuatan password.
    val kekuatan: KekuatanPassword get() = kekuatanPassword(password)

    // Semua kolom valid, syarat disetujui, dan username tersedia.
    val formValid: Boolean
        get() = FieldDaftar.entries.all { validasi(it) == null } && setuju &&
            statusUsername == StatusUsername.Tersedia

    // Tombol Daftar aktif.
    val bisaDaftar: Boolean get() = formValid && !isLoading && !sedangGoogle

    /** Form & tombol aktif jika tidak ada proses yang berjalan. */
    val aktif: Boolean get() = !isLoading && !sedangGoogle && hasilGoogle == null
}

// Logika Daftar: validasi isian, cek username, lalu buat akun.
@OptIn(FlowPreview::class)
class RegisterViewModel(
    private val authRepository: AuthRepository,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Error daftar dengan Google, sekali tampil di Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    /** Username terakhir yang diketik; dicek setelah berhenti mengetik 500 ms. */
    private val usernameDiketik = MutableStateFlow("")

    // Cek ketersediaan username otomatis setelah pengguna berhenti mengetik setengah detik.
    init {
        viewModelScope.launch {
            usernameDiketik.debounce(500).collectLatest { username ->
                if (validasiUsername(username) != null) return@collectLatest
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

    // Fungsi on...Change dipanggil setiap kali isi kolomnya berubah.
    fun onNamaChange(v: String) = ubah { copy(nama = v) }

    /**
     * Teks tidak diubah di sini: mengubah teks yang sedang disusun keyboard (mis. ke huruf kecil)
     * bisa membuat huruf hilang. Tampilan huruf kecil diurus VisualTransformation di layar.
     */
    fun onUsernameChange(v: String) {
        ubah { copy(username = v, statusUsername = StatusUsername.BelumDicek) }
        usernameDiketik.value = normalisasiUsername(v)
    }

    fun onEmailChange(v: String) = ubah { copy(email = v) }

    // Hanya menerima angka, +, spasi, dan strip.
    fun onNoHpChange(v: String) = ubah { copy(noHp = v.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }) }

    fun onPasswordChange(v: String) = ubah { copy(password = v) }

    fun onKonfirmasiChange(v: String) = ubah { copy(konfirmasi = v) }

    // Centang persetujuan syarat dan ketentuan.
    fun onSetujuChange(v: Boolean) = ubah { copy(setuju = v) }

    // Ikon mata: tampilkan atau sembunyikan password.
    fun togglePasswordTerlihat() = _uiState.update { it.copy(passwordTerlihat = !it.passwordTerlihat) }

    /** Field kehilangan fokus setelah difokuskan → mulai tampilkan error-nya. */
    fun sentuh(field: FieldDaftar) = _uiState.update { it.copy(disentuh = it.disentuh + field) }

    // Tombol Daftar. Jika belum lengkap, tampilkan error di semua kolom; jika lengkap, buat akun.
    fun daftar() {
        val s = _uiState.value
        if (!s.bisaDaftar) {
            _uiState.update { it.copy(disentuh = FieldDaftar.entries.toSet()) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val hasil = authRepository.register(
                DataPendaftaran(
                    nama = s.nama.trim(),
                    username = s.usernameNormal,
                    email = s.email.trim(),
                    noHp = normalisasiNoHp(s.noHp),
                    password = s.password,
                ),
            )
            _uiState.update { st ->
                hasil.fold(
                    onSuccess = { st.copy(isLoading = false, berhasil = it) },
                    onFailure = { e ->
                        val pesan = e.toPesanIndonesia()
                        st.copy(
                            isLoading = false,
                            error = pesan,
                            statusUsername = if (pesan == PESAN_USERNAME_DIPAKAI) StatusUsername.Dipakai else st.statusUsername,
                        )
                    },
                )
            }
        }
    }

    /** Daftar dengan Google: fungsi yang sama dengan "Masuk dengan Google" di Login. */
    fun daftarDenganGoogle(activity: Activity) {
        if (!_uiState.value.aktif) return
        if (!statusKoneksi.online.value) {
            _pesan.trySend(PESAN_TANPA_KONEKSI)
            return
        }
        _uiState.update { it.copy(sedangGoogle = true, error = null) }
        viewModelScope.launch {
            val hasil = authRepository.masukDenganGoogle(activity)
            hasil.exceptionOrNull()?.let { e ->
                // Pilihan akun ditutup pengguna: diam saja.
                if (e !is LoginGoogleDibatalkan) _pesan.send(e.toPesanIndonesia())
            }
            _uiState.update { it.copy(sedangGoogle = false, hasilGoogle = hasil.getOrNull()) }
        }
    }

    /** Ubah isi form dan hapus error server sebelumnya. */
    private fun ubah(perubahan: RegisterUiState.() -> RegisterUiState) =
        _uiState.update { it.perubahan().copy(error = null) }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                RegisterViewModel(authRepository = c.authRepository, statusKoneksi = c.statusKoneksi)
            }
        }
    }
}
