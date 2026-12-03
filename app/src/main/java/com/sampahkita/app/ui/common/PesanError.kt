package com.sampahkita.app.ui.common

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.repository.OperasiGagalException

/** Petakan exception (Firebase/aturan bisnis) ke pesan ramah berbahasa Indonesia. */
fun Throwable.toPesanIndonesia(): String {
    val rantai = generateSequence(this) { it.cause }.toList()
    // Pesan yang memang ditulis untuk pengguna, mis. "Tiket sudah dipakai".
    rantai.firstOrNull { it is OperasiGagalException || it is AuthException }?.message?.let { return it }
    if (rantai.any { it is FirebaseNetworkException }) return "Tidak ada koneksi internet"
    val firestore = rantai.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (firestore?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        -> "Tidak ada koneksi internet"
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Akses ditolak. Coba keluar lalu masuk lagi."
        FirebaseFirestoreException.Code.NOT_FOUND -> "Data tidak ditemukan"
        // Paling sering: indeks komposit di firestore.indexes.json belum di-deploy.
        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> "Data belum siap di server (indeks Firestore belum dibuat)"
        else -> "Terjadi kesalahan, coba lagi"
    }
}
