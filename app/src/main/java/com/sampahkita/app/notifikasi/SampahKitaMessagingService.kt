package com.sampahkita.app.notifikasi

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.sampahkita.app.SampahKitaApp

/**
 * Penerima Firebase Cloud Messaging. Belum dipakai: push saat aplikasi ditutup butuh
 * Cloud Functions (paket Blaze) yang mengirim pesan ke `users/{uid}.fcmToken`.
 * Selama aplikasi berjalan, pop-up dibuat oleh [PemantauNotifikasi].
 */
class SampahKitaMessagingService : FirebaseMessagingService() {

    /** Deprecated sejak FCM 25.1; alasannya di PemantauNotifikasi.ambilTokenFcm. */
    @Deprecated("Registration token klasik FCM")
    override fun onNewToken(token: String) {
        (application as SampahKitaApp).container.pemantauNotifikasi.tokenFcmBaru(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // TODO: FCM push via Cloud Functions
    }
}
