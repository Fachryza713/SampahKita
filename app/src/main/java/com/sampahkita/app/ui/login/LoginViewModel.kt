package com.sampahkita.app.ui.login

import android.app.Activity
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.HasilGoogle
import com.sampahkita.app.data.auth.LoginGoogleDibatalkan
import com.sampahkita.app.data.koneksi.StatusKoneksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.PESAN_TANPA_KONEKSI
import com.sampahkita.app.ui.common.toPesanIndonesia
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
sealed interface LoginStatus {
    data object Idle : LoginStatus
    data object Loading : LoginStatus
    /** Proses tombol "Masuk dengan Google". */
    data object LoadingGoogle : LoginStatus
    data class Error(val pesan: String) : LoginStatus
    data class Sukses(val user: User) : LoginStatus
    /** Akun Google baru → halaman Lengkapi Profil. */
    data object PerluLengkapiProfil : LoginStatus
}

@Immutable
data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val passwordTerlihat: Boolean = false,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val status: LoginStatus = LoginStatus.Idle,
) {
    val isLoading: Boolean get() = status is LoginStatus.Loading || status is LoginStatus.LoadingGoogle
}

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val statusKoneksi: StatusKoneksi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _pesan = Channel<String>(Channel.BUFFERED)
    /** Error login Google, sekali tampil di Snackbar. */
    val pesan: Flow<String> = _pesan.receiveAsFlow()

    fun onIdentifierChange(value: String) = _uiState.update {
        it.copy(identifier = value, identifierError = null, status = it.clearedError())
    }

    fun onPasswordChange(value: String) = _uiState.update {
        it.copy(password = value, passwordError = null, status = it.clearedError())
    }

    fun togglePasswordTerlihat() = _uiState.update { it.copy(passwordTerlihat = !it.passwordTerlihat) }

    fun login() {
        val state = _uiState.value
        if (state.isLoading) return
        val identifierError = if (state.identifier.isBlank()) "Username atau email wajib diisi" else null
        val passwordError = if (state.password.isEmpty()) "Password wajib diisi" else null
        if (identifierError != null || passwordError != null) {
            _uiState.update { it.copy(identifierError = identifierError, passwordError = passwordError) }
            return
        }
        _uiState.update { it.copy(status = LoginStatus.Loading) }
        viewModelScope.launch {
            val hasil = authRepository.login(state.identifier, state.password)
            _uiState.update { it.copy(status = hasil.toStatus()) }
        }
    }

    /** Pilih akun Google lalu masuk; akun baru diarahkan ke Lengkapi Profil. */
    fun masukDenganGoogle(activity: Activity) {
        if (_uiState.value.isLoading) return
        if (!statusKoneksi.online.value) {
            _pesan.trySend(PESAN_TANPA_KONEKSI)
            return
        }
        _uiState.update { it.copy(status = LoginStatus.LoadingGoogle) }
        viewModelScope.launch {
            val status = authRepository.masukDenganGoogle(activity).fold(
                onSuccess = { hasil ->
                    when (hasil) {
                        is HasilGoogle.SudahPunyaProfil -> LoginStatus.Sukses(hasil.user)
                        is HasilGoogle.PerluLengkapiProfil -> LoginStatus.PerluLengkapiProfil
                    }
                },
                onFailure = { e ->
                    // Pilihan akun ditutup pengguna: diam saja.
                    if (e !is LoginGoogleDibatalkan) _pesan.send(e.toPesanIndonesia())
                    LoginStatus.Idle
                },
            )
            _uiState.update { it.copy(status = status) }
        }
    }

    private fun LoginUiState.clearedError(): LoginStatus =
        if (status is LoginStatus.Error) LoginStatus.Idle else status

    private fun Result<User>.toStatus(): LoginStatus = fold(
        onSuccess = { LoginStatus.Sukses(it) },
        onFailure = { LoginStatus.Error(it.toPesanIndonesia()) },
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                LoginViewModel(
                    authRepository = c.authRepository,
                    statusKoneksi = c.statusKoneksi,
                )
            }
        }
    }
}
