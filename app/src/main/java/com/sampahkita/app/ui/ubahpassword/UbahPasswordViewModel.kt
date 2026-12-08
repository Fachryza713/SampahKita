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

const val PESAN_PASSWORD_DIUBAH = "Password berhasil diubah"

enum class FieldPassword { LAMA, BARU, KONFIRMASI }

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
    fun validasi(field: FieldPassword): String? = when (field) {
        FieldPassword.LAMA -> if (passwordLama.isEmpty()) "Password lama wajib diisi" else null
        FieldPassword.BARU -> validasiPassword(passwordBaru)
            ?: if (passwordBaru == passwordLama) "Tidak boleh sama dengan password lama" else null
        FieldPassword.KONFIRMASI -> validasiKonfirmasi(passwordBaru, konfirmasi)
    }

    fun errorUntuk(field: FieldPassword): String? =
        (if (field == FieldPassword.LAMA) errorLama else null)
            ?: if (field in disentuh) validasi(field) else null

    val kekuatan: KekuatanPassword get() = kekuatanPassword(passwordBaru)

    val bisaSimpan: Boolean
        get() = FieldPassword.entries.all { validasi(it) == null } && errorLama == null && !isLoading && !tersimpan &&
            !dikelolaGoogle
}

class UbahPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(UbahPasswordUiState(dikelolaGoogle = !authRepository.akunPunyaPassword()))
    val uiState: StateFlow<UbahPasswordUiState> = _uiState.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Pesan error sekali tampil untuk Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    fun onPasswordLamaChange(v: String) = _uiState.update { it.copy(passwordLama = v, errorLama = null) }

    fun onPasswordBaruChange(v: String) = _uiState.update { it.copy(passwordBaru = v) }

    fun onKonfirmasiChange(v: String) = _uiState.update { it.copy(konfirmasi = v) }

    fun toggleTerlihat(field: FieldPassword) = _uiState.update {
        it.copy(terlihat = if (field in it.terlihat) it.terlihat - field else it.terlihat + field)
    }

    /** Field kehilangan fokus setelah difokuskan → mulai tampilkan error-nya. */
    fun sentuh(field: FieldPassword) = _uiState.update { it.copy(disentuh = it.disentuh + field) }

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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { UbahPasswordViewModel(appContainer().authRepository) }
        }
    }
}
