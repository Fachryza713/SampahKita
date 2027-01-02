package com.sampahkita.app.ui.notifikasi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.preferences.NotifikasiPreferences
import com.sampahkita.app.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Mengatur supaya izin notifikasi hanya ditanyakan sekali.
class IzinNotifikasiViewModel(private val preferences: NotifikasiPreferences) : ViewModel() {

    /** null selama preferensi dibaca (dialog jangan tampil dulu). */
    val sudahDitanya: StateFlow<Boolean?> = preferences.izinSudahDitanya
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Simpan bahwa dialog izin sudah dijawab.
    fun tandaiSudahDitanya() {
        viewModelScope.launch { preferences.tandaiIzinSudahDitanya() }
    }

    // Factory: cara membuat ViewModel ini dengan repository dari AppContainer (DI manual).
    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { IzinNotifikasiViewModel(appContainer().notifikasiPreferences) }
        }
    }
}
