package com.sampahkita.app.notifikasi

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.sampahkita.app.MainActivity
import com.sampahkita.app.R
import com.sampahkita.app.data.auth.AuthRepository
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.repository.NotifikasiRepository
import com.sampahkita.app.data.repository.UserRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Pop-up notifikasi sistem selama proses aplikasi hidup (foreground maupun latar belakang):
 * memantau `users/{uid}/notifikasi` milik user yang login dan menampilkan [NotificationCompat]
 * untuk setiap dokumen baru. Juga menyimpan token FCM ke `users/{uid}.fcmToken`.
 *
 * Push saat aplikasi benar-benar ditutup butuh FCM + Cloud Functions (lihat
 * [SampahKitaMessagingService]).
 */
class PemantauNotifikasi(
    private val context: Context,
    private val authRepository: AuthRepository,
    private val notifikasiRepository: NotifikasiRepository,
    private val userRepository: UserRepository,
    /** false saat memakai data palsu: FCM butuh Firebase. */
    private val pakaiFcm: Boolean,
    private val scope: CoroutineScope,
) {

    /** Dipanggil sekali di Application.onCreate. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun mulai() {
        scope.launch {
            var uidSebelumnya: String? = null
            // Ganti akun / logout → listener lama dilepas (collectLatest).
            authRepository.currentUser.map { it?.id }.distinctUntilChanged().collectLatest { uid ->
                // Pop-up akun sebelumnya tidak boleh tertinggal di HP yang dipakai bergantian.
                if (uidSebelumnya != null) NotificationManagerCompat.from(context).cancelAll()
                uidSebelumnya = uid
                if (uid == null) return@collectLatest
                if (pakaiFcm) launch { ambilTokenFcm()?.let { simpanToken(uid, it) } }
                notifikasiRepository.notifikasiBaru(uid)
                    .catch { e -> Log.w(TAG, "Listener notifikasi berhenti", e) }
                    .collect { tampilkan(it) }
            }
        }
    }

    /** Token FCM berganti (dari [SampahKitaMessagingService.onNewToken]). */
    fun tokenFcmBaru(token: String) {
        scope.launch {
            val uid = authRepository.currentUser.first()?.id ?: return@launch
            simpanToken(uid, token)
        }
    }

    /**
     * Registration token klasik: yang dipakai Cloud Functions / Admin SDK `send({ token })`.
     * Ditandai deprecated sejak FCM 25.1 demi jalur baru berbasis Installation ID
     * (`register()` + `onRegistered`), yang wajib opt-in lewat meta-data dan mengirim pesan
     * ke FID, bukan ke token. Jalur itu baru dipertimbangkan saat Cloud Functions dibuat.
     */
    @Suppress("DEPRECATION")
    private suspend fun ambilTokenFcm(): String? = try {
        FirebaseMessaging.getInstance().token.await()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Mis. emulator tanpa Google Play Services.
        Log.w(TAG, "Token FCM tidak tersedia", e)
        null
    }

    // Simpan token HP ke profil pengguna; gagal tidak mengganggu aplikasi, cukup dicatat.
    private suspend fun simpanToken(uid: String, token: String) {
        try {
            userRepository.simpanFcmToken(uid, token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan token FCM", e)
        }
    }

    // Munculkan pop-up notifikasi Android. Jika diketuk, aplikasi membuka halaman Notifikasi.
    private fun tampilkan(n: Notifikasi) {
        val izin = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!izin) return

        val bukaAplikasi = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_BUKA_NOTIFIKASI, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            bukaAplikasi,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notifikasi = NotificationCompat.Builder(context, KANAL_TRANSAKSI)
            .setSmallIcon(R.drawable.ic_notifikasi)
            .setColor(ContextCompat.getColor(context, R.color.notifikasi_aksen))
            .setContentTitle(n.judul)
            .setContentText(n.isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.isi))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(n.id.hashCode(), notifikasi)
        } catch (e: SecurityException) {
            // Izin dicabut di antara pengecekan dan notify.
            Log.w(TAG, "Izin notifikasi ditolak", e)
        }
    }

    // Label Logcat untuk file ini.
    private companion object {
        const val TAG = "PemantauNotifikasi"
    }
}
