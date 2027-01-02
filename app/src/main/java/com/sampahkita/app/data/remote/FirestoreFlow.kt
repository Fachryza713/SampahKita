package com.sampahkita.app.data.remote

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Snapshot listener sebagai Flow (real-time). Saat offline, data dari cache lokal tetap dikirim.
 * Listener dilepas begitu Flow berhenti dikoleksi; error menutup Flow dengan exception tersebut.
 */
fun Query.snapshotFlow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        when {
            error != null -> close(error)
            snapshot != null -> trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

// Pantau satu dokumen secara real-time sebagai Flow. Listener dilepas otomatis saat tidak dipakai lagi.
fun DocumentReference.snapshotFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        when {
            error != null -> close(error)
            snapshot != null -> trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/** Lama menunggu konfirmasi server untuk penulisan biasa (bukan transaksi). */
private const val BATAS_TUNGGU_TULIS_MS = 4_000L

/**
 * Tunggu penulisan biasa dikonfirmasi server, maksimal [batasMs] (bawaan [BATAS_TUNGGU_TULIS_MS]).
 * Offline: `await()` baru selesai setelah online lagi, padahal data sudah tersimpan di cache dan
 * langsung terlihat di listener. Jadi setelah batas waktu, anggap berhasil (penulisan diantre).
 * Error yang datang sebelum batas waktu (mis. ditolak Security Rules) tetap dilempar.
 */
suspend fun Task<*>.tungguTulis(batasMs: Long = BATAS_TUNGGU_TULIS_MS) {
    addOnFailureListener { Log.w("FirestoreTulis", "Penulisan gagal", it) }
    withTimeoutOrNull(batasMs) { await() }
}
