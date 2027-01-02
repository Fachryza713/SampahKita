package com.sampahkita.app

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.sampahkita.app.di.AppContainer
import com.sampahkita.app.notifikasi.buatKanalNotifikasi

// Dijalankan sekali saat proses aplikasi dimulai, sebelum MainActivity. Menyiapkan semua yang dipakai bersama.
class SampahKitaApp : Application() {
    // Tempat semua repository; dipakai oleh setiap ViewModel.
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Harus sebelum Firestore dipakai: cache lokal agar data terakhir tetap tampil
        // dan penulisan diantre saat offline. Dilewati jika google-services.json belum ada.
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            Firebase.firestore.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings {})
            }
        }
        // Siapkan repository, kanal notifikasi, lalu mulai memantau notifikasi baru.
        container = AppContainer(this)
        buatKanalNotifikasi(this)
        container.pemantauNotifikasi.mulai()
    }
}
