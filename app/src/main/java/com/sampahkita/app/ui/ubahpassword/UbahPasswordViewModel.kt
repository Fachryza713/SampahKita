package com.sampahkita.app.ui.ubahpassword

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.PESAN_PASSWORD_LAMA_SALAH
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.ui.register.KekuatanPassword
import com.sampahkita.app.ui.register.kekuatanPassword
import com.sampahkita.app.ui.register.validasiKonfirmasi
import com.sampahkita.app.ui.register.validasiPassword
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Pesan yang tampil di Profil setelah berhasil.
const val PESAN_PASSWORD_DIUBAH = "Password berhasil diubah"

// Kolom di form Ubah Password.
enum class FieldPassword { LAMA, BARU, KONFIRMASI }

// Semua yang ditampilkan halaman Ubah Password.
@Immutable
data class UbahPasswordUiState(
    val passwordLama: String = "",
    val passwordBaru: String = "",
    val konfirmasi: String = "",
    /** Field yang isinya sedang ditampilkan (ikon mata). */
    val terlihat: Set<FieldPassword> = emptySet(),
    /** Field yang sudah disentuh; error hanya tampil untuk field ini. */
    val disentuh: Set<FieldPassword> = emptySet(),
    /** "Password lama salah" dari server; hilang saat password lama diketik ulang. */
    val errorLama: String? = null,
    val isLoading: Boolean = false,
    /** true setelah berhasil → layar kembali ke Profil. */
    val tersimpan: Boolean = false,
    /** Akun hanya masuk dengan Google (tanpa provider password): form disembunyikan. */
    val dikelolaGoogle: Boolean = false,
) {
    // Cek satu kolom; null berarti valid.
    fun validasi(field: FieldPassword): String? = when (field) {
        FieldPassword.LAMA -> if (passwordLama.isEmpty()) "Password lama wajib diisi" else null
        FieldPassword.BARU -> validasiPassword(passwordBaru)
            ?: if (passwordBaru == passwordLama) "Tidak boleh sama dengan password lama" else null
        FieldPassword.KONFIRMASI -> validasiKonfirmasi(passwordBaru, konfirmasi)
    }

    // Error dari server (password lama salah) didahulukan, lalu error isian yang sudah disentuh.
    fun errorUntuk(field: FieldPassword): String? =
        (if (field == FieldPassword.LAMA) errorLama else null)
            ?: if (field in disentuh) validasi(field) else null

    // Dipakai batang kekuatan password.
    val kekuatan: KekuatanPassword get() = kekuatanPassword(passwordBaru)

    // Tombol aktif jika semua kolom valid dan tidak sedang menyimpan.
    val bisaSimpan: Boolean
        get() = FieldPassword.entries.all { validasi(it) == null } && errorLama == null && !isLoading && !tersimpan &&
            !dikelolaGoogle
}

// Logika Ubah Password: server memeriksa password lama sebelum menggantinya.
class UbahPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(UbahPasswordUiState(dikelolaGoogle = !authRepository.akunPunyaPassword()))
    val uiState: StateFlow<UbahPasswordUiState> = _uiState.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan error sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    // Fungsi on...Change dipanggil setiap kali isi kolomnya berubah.
    fun onPasswordLamaChange(v: String) = _uiState.update { it.copy(passwordLama = v, errorLama = null) }

    fun onPasswordBaruChange(v: String) = _uiState.update { it.copy(passwordBaru = v) }

    fun onKonfirmasiChange(v: String) = _uiState.update { it.copy(konfirmasi = v) }

    // Ikon mata: tampilkan atau sembunyikan isi kolom.
    fun toggleTerlihat(field: FieldPassword) = _uiState.update {
        it.copy(terlihat = if (field in it.terlihat) it.terlihat - field else it.terlihat + field)
    }

    /** Field kehilangan fokus setelah difokuskan → mulai tampilkan error-nya. */
    fun sentuh(field: FieldPassword) = _uiState.update { it.copy(disentuh = it.disentuh + field) }

    // Kirim password baru; password lama yang salah ditandai langsung di kolomnya.
    fun simpan() {
        val s = _uiState.value
        // Tombol mati selama loading; cek ini juga menahan ketukan ganda sebelum recompose.
        if (!s.bisaSimpan) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            authRepository.ubahPassword(s.passwordLama, s.passwordBaru).fold(
                onSuccess = { _uiState.update { it.copy(isLoading = false, tersimpan = true) } },
                onFailure = { e ->
                    val pesan = e.toPesanIndonesia()
                    if (pesan == PESAN_PASSWORD_LAMA_SALAH) {
                        _uiState.update { it.copy(isLoading = false, errorLama = pesan) }
                    } else {
                        _uiState.update { it.copy(isLoading = false) }
                        _pesan.send(pesan)
                    }
                },
            )
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { UbahPasswordViewModel(appContainer().authRepository) }
        }
    }
}
