package com.sampahkita.app.data.lokasi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow

// Satu titik di peta (garis lintang dan bujur).
data class Koordinat(val lat: Double, val lng: Double)

private const val JARI_JARI_BUMI_KM = 6371.0

/** Jarak garis lurus antara dua titik (rumus haversine), dalam km. */
fun jarakKm(dari: Koordinat, lat: Double, lng: Double): Double {
    val dLat = Math.toRadians(lat - dari.lat)
    val dLng = Math.toRadians(lng - dari.lng)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(dari.lat)) * cos(Math.toRadians(lat)) * sin(dLng / 2).pow(2)
    return 2 * JARI_JARI_BUMI_KM * asin(sqrt(a))
}

/**
 * Lokasi HP terakhir yang diketahui, hanya jika izin lokasi sudah diberikan.
 * Tanpa izin, [lokasi] tetap null dan Bank Sampah diurutkan berdasarkan nama.
 */
class LokasiProvider(context: Context) {

    private val appContext = context.applicationContext

    private val _lokasi = MutableStateFlow<Koordinat?>(null)
    val lokasi: StateFlow<Koordinat?> = _lokasi.asStateFlow()

    // Benar jika pengguna sudah mengizinkan akses lokasi (perkiraan atau tepat).
    fun izinDiberikan(): Boolean = IZIN_LOKASI.any {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Ambil lokasi terakhir lalu minta satu lokasi terbaru. Tidak melakukan apa-apa tanpa izin. */
    @SuppressLint("MissingPermission") // dicek lewat izinDiberikan()
    fun perbarui() {
        if (!izinDiberikan()) return
        val lm = appContext.getSystemService(LocationManager::class.java) ?: return
        try {
            // getProviders hanya mengembalikan provider yang boleh diakses dengan izin yang ada.
            val providers = lm.getProviders(true)
            providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
                ?.let(::simpan)
            val provider = PRIORITAS_PROVIDER.firstOrNull { it in providers } ?: return
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                null as CancellationSignal?,
                ContextCompat.getMainExecutor(appContext),
            ) { lokasi -> lokasi?.let(::simpan) }
        } catch (e: SecurityException) {
            Log.w(TAG, "Izin lokasi dicabut", e)
        }
    }

    /** true jika setelan Lokasi/GPS HP menyala. */
    fun lokasiHpAktif(): Boolean {
        val lm = appContext.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /**
     * Pantau lokasi HP selama Flow ini dikoleksi (layar Peta terbuka): titik biru dan jarak ikut
     * bergerak. Memakai LocationManager bawaan Android (tanpa Google Play Services) agar jalan juga
     * di Genymotion. Tanpa izin, Flow langsung selesai.
     */
    @SuppressLint("MissingPermission") // dicek lewat izinDiberikan()
    fun pantau(): Flow<Unit> = callbackFlow {
        val lm = appContext.getSystemService(LocationManager::class.java)
        if (!izinDiberikan() || lm == null) {
            close()
            return@callbackFlow
        }
        // LocationListenerCompat: metode lain punya implementasi bawaan, aman di Android 8–10.
        val listener = LocationListenerCompat { simpan(it) }
        try {
            lm.getProviders(true).filter { it in PROVIDER_PANTAU }.forEach { provider ->
                lm.requestLocationUpdates(provider, INTERVAL_PANTAU_MS, JARAK_PANTAU_M, listener, Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Izin lokasi dicabut", e)
        }
        perbarui()
        awaitClose { lm.removeUpdates(listener) }
    }

    // Simpan lokasi terbaru; layar yang memantau langsung ikut berubah.
    private fun simpan(lokasi: Location) {
        _lokasi.value = Koordinat(lokasi.latitude, lokasi.longitude)
    }

    // Label Logcat dan daftar izin lokasi yang diminta.
    companion object {
        private const val TAG = "LokasiProvider"

        /** Lokasi perkiraan sudah cukup; FINE ikut diminta agar pengguna bisa memilih. */
        val IZIN_LOKASI = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )

        private val PRIORITAS_PROVIDER = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )

        private val PROVIDER_PANTAU = setOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        private const val INTERVAL_PANTAU_MS = 5_000L
        private const val JARAK_PANTAU_M = 10f
    }
}
