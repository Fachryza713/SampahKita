package com.sampahkita.app.notifikasi

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat

/** Id channel notifikasi sistem untuk setoran, pencairan, dan info akun. */
const val KANAL_TRANSAKSI = "sampahkita_transaksi"

/** Extra Intent MainActivity: true jika dibuka dari pop-up notifikasi → buka halaman Notifikasi. */
const val EXTRA_BUKA_NOTIFIKASI = "com.sampahkita.app.extra.BUKA_NOTIFIKASI"

/** Dipanggil di Application.onCreate; aman dipanggil berulang. */
fun buatKanalNotifikasi(context: Context) {
    val kanal = NotificationChannelCompat.Builder(KANAL_TRANSAKSI, NotificationManagerCompat.IMPORTANCE_HIGH)
        .setName("Transaksi")
        .setDescription("Setoran dikonfirmasi, pencairan saldo, dan info akun")
        .build()
    NotificationManagerCompat.from(context).createNotificationChannel(kanal)
}
