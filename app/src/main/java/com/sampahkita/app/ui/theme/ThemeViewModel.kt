package com.sampahkita.app.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sampahkita.app.data.preferences.ThemeMode
import com.sampahkita.app.data.preferences.ThemePreferences
import com.sampahkita.app.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ThemeViewModel(private val preferences: ThemePreferences) : ViewModel() {

    private val _themeMode = MutableStateFlow(ThemeMode.SISTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _sudahDimuat = MutableStateFlow(false)

    /**
     * true setelah pilihan tersimpan terbaca dari DataStore. [themeMode] selalu diisi
     * lebih dulu, jadi saat ini bernilai true, [themeMode] sudah berisi pilihan tersimpan.
     */
    val sudahDimuat: StateFlow<Boolean> = _sudahDimuat.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.themeMode.collect { mode ->
                _themeMode.value = mode
                _sudahDimuat.value = true
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ThemeViewModel(appContainer().themePreferences) }
        }
    }
}
