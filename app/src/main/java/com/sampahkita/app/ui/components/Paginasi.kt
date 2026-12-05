package com.sampahkita.app.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Halaman berikutnya dimuat saat item terakhir yang terlihat berjarak sekian dari akhir daftar. */
private const val JARAK_MUAT_LAGI = 5

/** contentType baris skeleton "memuat halaman berikutnya" di akhir LazyColumn. */
const val TIPE_MUAT_LAGI = "muatLagi"

/**
 * Paginasi: panggil [onMuatLagi] saat [listState] di-scroll mendekati akhir dan [bisaMuatLagi].
 * Posisi scroll dibaca lewat derivedStateOf, jadi scroll biasa tidak memicu rekomposisi.
 */
@Composable
fun MuatLagiSaatDekatAkhir(listState: LazyListState, bisaMuatLagi: Boolean, onMuatLagi: () -> Unit) {
    val dekatAkhir by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val terakhir = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && terakhir >= info.totalItemsCount - JARAK_MUAT_LAGI
        }
    }
    val muatLagi by rememberUpdatedState(onMuatLagi)
    LaunchedEffect(dekatAkhir, bisaMuatLagi) {
        if (dekatAkhir && bisaMuatLagi) muatLagi()
    }
}
