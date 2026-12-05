package com.sampahkita.app.ui.editprofil

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

const val PESAN_PROFIL_DIPERBARUI = "Profil berhasil diperbarui"

enum class FieldEdit { NAMA, USERNAME, NO_HP }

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
) {
    val usernameNormal: String get() = normalisasiUsername(username)

    val usernameBerubah: Boolean get() = awal != null && usernameNormal != awal.username.lowercase()

    /** Username lama yang tidak diubah selalu dianggap valid. */
    fun validasi(field: FieldEdit): String? = when (field) {
        FieldEdit.NAMA -> validasiNama(nama)
        FieldEdit.USERNAME -> if (usernameBerubah) validasiUsername(usernameNormal) else null
        FieldEdit.NO_HP -> validasiNoHp(noHp)
    }

    fun errorUntuk(field: FieldEdit): String? = if (field in diubah) validasi(field) else null

    val adaPerubahan: Boolean
        get() = awal != null &&
            (nama.trim() != awal.nama || usernameBerubah || normalisasiNoHp(noHp) != awal.noHp)

    val formValid: Boolean
        get() = FieldEdit.entries.all { validasi(it) == null } &&
            (!usernameBerubah || statusUsername == StatusUsername.Tersedia)

    val bisaSimpan: Boolean get() = adaPerubahan && formValid && !isLoading && !tersimpan
}

@OptIn(FlowPreview::class)
class EditProfilViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfilUiState())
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

    fun onNamaChange(v: String) = _uiState.update { it.copy(nama = v, diubah = it.diubah + FieldEdit.NAMA) }

    /** Teks tidak diubah ke huruf kecil di sini (lihat RegisterViewModel.onUsernameChange). */
    fun onUsernameChange(v: String) {
        _uiState.update {
            it.copy(username = v, statusUsername = StatusUsername.BelumDicek, diubah = it.diubah + FieldEdit.USERNAME)
        }
        usernameDiketik.value = normalisasiUsername(v)
    }

    fun onNoHpChange(v: String) = _uiState.update {
        it.copy(noHp = v.filter { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' }, diubah = it.diubah + FieldEdit.NO_HP)
    }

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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                EditProfilViewModel(c.authRepository, c.userRepository)
            }
        }
    }
}
