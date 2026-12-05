package com.sampahkita.app.ui.register

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataPendaftaran
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FieldDaftar { NAMA, USERNAME, EMAIL, NO_HP, PASSWORD, KONFIRMASI }

@Immutable
sealed interface StatusUsername {
    /** Belum dicek (kosong, format salah, atau sedang diketik). */
    data object BelumDicek : StatusUsername
    data object Mengecek : StatusUsername
    data object Tersedia : StatusUsername
    data object Dipakai : StatusUsername
    data class GagalCek(val pesan: String) : StatusUsername
}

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
) {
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

    val usernameNormal: String get() = normalisasiUsername(username)

    val kekuatan: KekuatanPassword get() = kekuatanPassword(password)

    val formValid: Boolean
        get() = FieldDaftar.entries.all { validasi(it) == null } && setuju &&
            statusUsername == StatusUsername.Tersedia

    val bisaDaftar: Boolean get() = formValid && !isLoading
}

@OptIn(FlowPreview::class)
class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    /** Username terakhir yang diketik; dicek setelah berhenti mengetik 500 ms. */
    private val usernameDiketik = MutableStateFlow("")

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

    fun onNoHpChange(v: String) = ubah { copy(noHp = v.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }) }

    fun onPasswordChange(v: String) = ubah { copy(password = v) }

    fun onKonfirmasiChange(v: String) = ubah { copy(konfirmasi = v) }

    fun onSetujuChange(v: Boolean) = ubah { copy(setuju = v) }

    fun togglePasswordTerlihat() = _uiState.update { it.copy(passwordTerlihat = !it.passwordTerlihat) }

    /** Field kehilangan fokus setelah difokuskan → mulai tampilkan error-nya. */
    fun sentuh(field: FieldDaftar) = _uiState.update { it.copy(disentuh = it.disentuh + field) }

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

    /** Ubah isi form dan hapus error server sebelumnya. */
    private fun ubah(perubahan: RegisterUiState.() -> RegisterUiState) =
        _uiState.update { it.perubahan().copy(error = null) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { RegisterViewModel(appContainer().authRepository) }
        }
    }
}
