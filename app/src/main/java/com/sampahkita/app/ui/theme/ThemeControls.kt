package com.sampahkita.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import com.sampahkita.app.data.preferences.ThemeMode

/**
 * Ikon matahari/bulan untuk TopAppBar: satu-satunya kontrol tema, beralih Terang ↔ Gelap.
 * Ikon menunjukkan aksi berikutnya: bulan saat terang, matahari saat gelap.
 */
@Composable
fun ThemeToggleButton(isDark: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
            contentDescription = if (isDark) "Ganti ke mode terang" else "Ganti ke mode gelap",
        )
    }
}

/** Mode tujuan saat ikon tema ditekan. */
fun toggledThemeMode(isDark: Boolean): ThemeMode =
    if (isDark) ThemeMode.TERANG else ThemeMode.GELAP
