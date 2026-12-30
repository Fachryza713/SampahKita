package com.sampahkita.app.ui.splash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sampahkita.app.ui.components.LogoSampahKita
import com.sampahkita.app.ui.components.NamaSampahKita
import kotlinx.coroutines.delay

/**
 * false selama animasi pembuka masih berjalan. Dialog adalah jendela terpisah yang tidak tertutup
 * [SplashAnimasi], jadi dialog yang muncul sendiri di layar pertama harus menunggu nilai ini true.
 */
val LocalPembukaSelesai = compositionLocalOf { true }

/** Sesi biasanya terbaca dari cache sebelum jeda ini habis, jadi logo tidak muncul sekilas. */
private const val JEDA_TAMPIL_MS = 400L

/**
 * Logo diam untuk pembukaan tanpa animasi (dari notifikasi, dibuat ulang) selama tujuan awal belum
 * diketahui: di keadaan itu [SplashAnimasi] hanya menggambar latar, sehingga layar tampak kosong
 * jika internet lambat.
 */
@Composable
fun LogoMenunggu() {
    var tampil by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(JEDA_TAMPIL_MS)
        tampil = true
    }
    if (!tampil) return
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        LogoSampahKita(112.dp)
        NamaSampahKita()
    }
}
