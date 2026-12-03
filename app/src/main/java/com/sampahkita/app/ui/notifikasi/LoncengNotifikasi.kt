package com.sampahkita.app.ui.notifikasi

import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.repository.NotifikasiRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Ikon lonceng di TopAppBar beranda, dengan badge jumlah notifikasi belum dibaca. */
@Composable
fun LoncengNotifikasi(jumlahBelumDibaca: Int, onClick: () -> Unit) {
    val badge = teksBadge(jumlahBelumDibaca)
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (badge != null) Badge { Text(badge) } }) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = if (badge == null) "Notifikasi" else "Notifikasi, $badge belum dibaca",
            )
        }
    }
}

/** Jumlah belum dibaca milik user yang login, untuk ViewModel beranda. Gagal dimuat → 0. */
@OptIn(ExperimentalCoroutinesApi::class)
fun jumlahBelumDibaca(authRepository: AuthRepository, notifikasiRepository: NotifikasiRepository): Flow<Int> =
    authRepository.currentUser.map { it?.id }.distinctUntilChanged().flatMapLatest { uid ->
        if (uid == null) {
            flowOf(0)
        } else {
            notifikasiRepository.jumlahBelumDibaca(uid).catch { e ->
                Log.w("LoncengNotifikasi", "Gagal memuat jumlah belum dibaca", e)
                emit(0)
            }
        }
    }
