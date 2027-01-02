package com.sampahkita.app.ui.lupapassword

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.di.appContainer
import com.sampahkita.app.ui.common.toPesanIndonesia
import com.sampahkita.app.ui.register.validasiEmail
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Jeda sebelum link reset boleh dikirim ulang. */
const val JEDA_KIRIM_ULANG_DETIK = 60

/** Sengaja sama untuk email terdaftar maupun tidak. */
const val PESAN_LINK_TERKIRIM =
    "Jika email terdaftar, link reset sudah dikirim. Cek kotak masuk atau folder spam."

// Semua yang ditampilkan halaman Lupa Password.
@Immutable
data class LupaPasswordUiState(
    /** Email atau username. */
    val identifier: String = "",
    val disentuh: Boolean = false,
    val isLoading: Boolean = false,
    /** true setelah permintaan pertama berhasil → tampilkan [PESAN_LINK_TERKIRIM]. */
    val terkirim: Boolean = false,
    /** Sisa detik sebelum boleh kirim ulang; 0 = boleh. */
    val sisaDetik: Int = 0,
    /** Error jaringan/batas percobaan dari server. */
    val error: String? = null,
) {
    /** Ada "@" → dicek sebagai email; selain itu dianggap username. */
    val errorIdentifier: String?
        get() {
            val v = identifier.trim()
            return when {
                v.isEmpty() -> "Email atau username wajib diisi"
                '@' in v -> validasiEmail(v)
                else -> null
            }
        }

    // Error baru tampil setelah kolomnya disentuh.
    fun errorTampil(): String? = if (disentuh) errorIdentifier else null

    // Tombol aktif jika isian valid, tidak sedang mengirim, dan hitung mundur sudah habis.
    val bisaKirim: Boolean get() = errorIdentifier == null && !isLoading && sisaDetik == 0
}

// Logika Lupa Password: kirim link reset dan hitung mundur kirim ulang.
class LupaPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LupaPasswordUiState())
    val uiState: StateFlow<LupaPasswordUiState> = _uiState.asStateFlow()

    // Proses hitung mundur yang sedang berjalan.
    private var hitungMundur: Job? = null

    // Dipanggil setiap kali email/username diketik.
    fun onIdentifierChange(v: String) = _uiState.update { it.copy(identifier = v, error = null) }

    // Kolom ditinggalkan: error mulai boleh ditampilkan.
    fun sentuh() = _uiState.update { it.copy(disentuh = true) }

    // Kirim link reset; jika berhasil, tombol dikunci 60 detik supaya tidak dikirim berkali-kali.
    fun kirim() {
        val s = _uiState.value
        if (!s.bisaKirim) {
            _uiState.update { it.copy(disentuh = true) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            authRepository.kirimLinkResetPassword(s.identifier.trim()).fold(
                onSuccess = {
                    // sisaDetik diisi bersamaan agar tombol tidak sempat aktif sesaat.
                    _uiState.update { it.copy(isLoading = false, terkirim = true, sisaDetik = JEDA_KIRIM_ULANG_DETIK) }
                    mulaiHitungMundur()
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.toPesanIndonesia()) }
                },
            )
        }
    }

    // Kurangi sisa detik satu per satu sampai 0.
    private fun mulaiHitungMundur() {
        hitungMundur?.cancel()
        hitungMundur = viewModelScope.launch {
            for (detik in JEDA_KIRIM_ULANG_DETIK downTo 1) {
                _uiState.update { it.copy(sisaDetik = detik) }
                delay(1_000)
            }
            _uiState.update { it.copy(sisaDetik = 0) }
        }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LupaPasswordViewModel(appContainer().authRepository) }
        }
    }
}
