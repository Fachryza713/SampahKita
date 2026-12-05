package com.sampahkita.app.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
sealed interface LoginStatus {
    data object Idle : LoginStatus
    data object Loading : LoginStatus
    data class Error(val pesan: String) : LoginStatus
    data class Sukses(val user: User) : LoginStatus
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
    val isLoading: Boolean get() = status is LoginStatus.Loading
}

class LoginViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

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
                )
            }
        }
    }
}
