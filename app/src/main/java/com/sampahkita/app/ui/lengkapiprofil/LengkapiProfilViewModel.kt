package com.sampahkita.app.ui.lengkapiprofil

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.auth.DataLengkapiProfil
import com.sampahkita.app.data.auth.PESAN_USERNAME_DIPAKAI
import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.ui.register.FieldDaftar
import com.sampahkita.app.ui.register.StatusUsername
import com.sampahkita.app.ui.register.normalisasiNoHp
import com.sampahkita.app.ui.register.normalisasiUsername
import com.sampahkita.app.ui.register.validasiNama
import com.sampahkita.app.ui.register.validasiNoHp
import com.sampahkita.app.ui.register.validasiUsername
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Field form Lengkapi Profil: seperti Daftar, tanpa email & password. */
val FIELD_LENGKAPI_PROFIL = listOf(FieldDaftar.NAMA, FieldDaftar.USERNAME, FieldDaftar.NO_HP)

// Semua yang ditampilkan halaman Lengkapi Profil.
@Immutable
data class LengkapiProfilUiState(
    /** Email akun Google; hanya ditampilkan, tidak bisa diubah. */
    val email: String = "",
    val nama: String = "",
    /** Persis seperti yang diketik (ditampilkan huruf kecil); pakai [usernameNormal] untuk logika. */
    val username: String = "",
    val noHp: String = "",
    val setuju: Boolean = false,
    /** Field yang sudah disentuh; error hanya tampil untuk field ini. */
    val disentuh: Set<FieldDaftar> = emptySet(),
    val statusUsername: StatusUsername = StatusUsername.BelumDicek,
    val isLoading: Boolean = false,
    /** Error dari server (username direbut, offline, dll.). */
    val error: String? = null,
    val tampilDialogBatal: Boolean = false,
    /** Sedang logout setelah "Batal, pakai akun lain". */
    val sedangKeluar: Boolean = false,
    /** Terisi setelah profil tersimpan → ke Beranda. */
    val tersimpan: User? = null,
    /** true setelah logout selesai → ke Login. */
    val keluar: Boolean = false,
) {
    // Cek satu kolom; null berarti valid.
    fun validasi(field: FieldDaftar): String? = when (field) {
        FieldDaftar.NAMA -> validasiNama(nama)
        FieldDaftar.USERNAME -> validasiUsername(usernameNormal)
        FieldDaftar.NO_HP -> validasiNoHp(noHp)
        else -> null
    }

    /** Error yang ditampilkan di bawah field (hanya setelah disentuh). */
    fun errorUntuk(field: FieldDaftar): String? = if (field in disentuh) validasi(field) else null

    val usernameNormal: String get() = normalisasiUsername(username)

    val formValid: Boolean
        get() = FIELD_LENGKAPI_PROFIL.all { validasi(it) == null } && setuju &&
            statusUsername == StatusUsername.Tersedia

    /** Ada proses berjalan atau layar sedang ditutup: form dan tombol nonaktif. */
    val sibuk: Boolean get() = isLoading || sedangKeluar || tersimpan != null || keluar

    val bisaSimpan: Boolean get() = formValid && !sibuk
}

// Logika Lengkapi Profil: akun Google baru wajib mengisi username dan no. HP dulu.
@OptIn(FlowPreview::class)
class LengkapiProfilViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LengkapiProfilUiState())
    val uiState: StateFlow<LengkapiProfilUiState> = _uiState.asStateFlow()

    /** Username terakhir yang diketik; dicek setelah berhenti mengetik 500 ms. */
    private val usernameDiketik = MutableStateFlow("")

    init {
        // Email & nama dari akun Google yang sedang masuk.
        viewModelScope.launch {
            val sesi = authRepository.statusSesi.filterIsInstance<StatusSesi.PerluLengkapiProfil>().first()
            _uiState.update {
                it.copy(email = sesi.email, nama = it.nama.ifEmpty { sesi.namaGoogle.orEmpty().trim() })
            }
        }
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

    // Dipanggil setiap kali nama diketik.
    fun onNamaChange(v: String) = ubah { copy(nama = v) }

    /** Teks tidak diubah ke huruf kecil di sini (lihat RegisterViewModel.onUsernameChange). */
    fun onUsernameChange(v: String) {
        ubah { copy(username = v, statusUsername = StatusUsername.BelumDicek) }
        usernameDiketik.value = normalisasiUsername(v)
    }

    // Hanya menerima angka, +, spasi, dan strip.
    fun onNoHpChange(v: String) = ubah { copy(noHp = v.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }) }

    // Centang persetujuan syarat dan ketentuan.
    fun onSetujuChange(v: Boolean) = ubah { copy(setuju = v) }

    /** Field kehilangan fokus setelah difokuskan → mulai tampilkan error-nya. */
    fun sentuh(field: FieldDaftar) = _uiState.update { it.copy(disentuh = it.disentuh + field) }

    // Simpan profil. Jika belum lengkap, tampilkan error di semua kolom.
    fun simpan() {
        val s = _uiState.value
        if (!s.bisaSimpan) {
            if (!s.sibuk) _uiState.update { it.copy(disentuh = it.disentuh + FIELD_LENGKAPI_PROFIL) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val hasil = authRepository.lengkapiProfil(
                DataLengkapiProfil(
                    nama = s.nama.trim(),
                    username = s.usernameNormal,
                    noHp = normalisasiNoHp(s.noHp),
                ),
            )
            _uiState.update { st ->
                hasil.fold(
                    onSuccess = { st.copy(isLoading = false, tersimpan = it) },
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

    /** "Batal, pakai akun lain" atau tombol back → minta konfirmasi dulu. */
    fun mintaBatal() {
        if (_uiState.value.sibuk) return
        _uiState.update { it.copy(tampilDialogBatal = true) }
    }

    // Tetap di halaman ini (batal keluar).
    fun tutupDialogBatal() = _uiState.update { it.copy(tampilDialogBatal = false) }

    /**
     * Logout (termasuk melupakan akun Google terpilih) lalu kembali ke Login. Akun Auth dibiarkan:
     * jika nanti masuk Google lagi dengan akun ini, halaman ini muncul lagi.
     */
    fun konfirmasiBatal() {
        if (_uiState.value.sibuk) return
        _uiState.update { it.copy(tampilDialogBatal = false, sedangKeluar = true) }
        viewModelScope.launch {
            authRepository.logout()
            _uiState.update { it.copy(keluar = true) }
        }
    }

    /** Ubah isi form dan hapus error server sebelumnya. */
    private fun ubah(perubahan: LengkapiProfilUiState.() -> LengkapiProfilUiState) =
        _uiState.update { it.perubahan().copy(error = null) }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LengkapiProfilViewModel(appContainer().authRepository) }
        }
    }
}
