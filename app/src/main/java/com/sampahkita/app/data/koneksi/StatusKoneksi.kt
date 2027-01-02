package com.sampahkita.app.data.koneksi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/** Pesan untuk aksi yang mengubah saldo saat HP offline. */
const val PESAN_BUTUH_KONEKSI = "Butuh koneksi internet"

/** Status koneksi internet HP, real-time. */
interface StatusKoneksi {
    /** true jika HP punya jaringan dengan akses internet. */
    val online: StateFlow<Boolean>
}

/** Jeda sebelum dianggap offline, agar banner tidak berkedip saat pindah Wi-Fi ↔ data seluler. */
private const val JEDA_OFFLINE_MS = 1_500L

/** [StatusKoneksi] dari `ConnectivityManager.NetworkCallback`; satu callback untuk seluruh aplikasi. */
@OptIn(ExperimentalCoroutinesApi::class)
class PemantauKoneksi(context: Context, scope: CoroutineScope) : StatusKoneksi {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    override val online: StateFlow<Boolean> = cm.onlineFlow()
        .transformLatest { online ->
            if (!online) delay(JEDA_OFFLINE_MS)
            emit(online)
        }
        .stateIn(scope, SharingStarted.Eagerly, cm.sedangOnline())
}

/**
 * Jaringan default HP sebagai `Flow<Boolean>`: true jika punya kemampuan internet.
 * Sengaja tidak mensyaratkan NET_CAPABILITY_VALIDATED: di beberapa jaringan validasi gagal walau
 * Firestore tetap bisa diakses, dan aksi saldo jangan sampai terkunci karena itu.
 */
fun ConnectivityManager.onlineFlow(): Flow<Boolean> = callbackFlow {
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }

        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    // Tanpa jaringan sama sekali, callback tidak dipanggil: kirim keadaan awal sendiri.
    trySend(sedangOnline())
    try {
        registerDefaultNetworkCallback(callback)
    } catch (e: RuntimeException) {
        // Mis. batas jumlah callback per aplikasi tercapai: anggap online agar aksi tidak terkunci.
        Log.w("PemantauKoneksi", "Gagal memantau koneksi", e)
        trySend(true)
    }
    awaitClose { runCatching { unregisterNetworkCallback(callback) } }
}.distinctUntilChanged()

// Cek langsung apakah jaringan yang aktif punya akses internet.
private fun ConnectivityManager.sedangOnline(): Boolean =
    getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
