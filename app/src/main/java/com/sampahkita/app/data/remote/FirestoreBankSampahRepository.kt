package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.lokasi.jarakKm
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.repository.BankSampahRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class FirestoreBankSampahRepository(
    private val db: FirebaseFirestore,
    private val lokasiProvider: LokasiProvider,
) : BankSampahRepository {

    override fun bankSampah(): Flow<List<BankSampah>> = combine(
        db.collection(FirestorePaths.BANK_SAMPAH).snapshotFlow().map { it.toObjects<BankSampahDto>() },
        lokasiProvider.lokasi,
    ) { list, posisi -> urutkanBankSampah(list, posisi) }
        .onStart { lokasiProvider.perbarui() }
}

/** Ada [posisi]: hitung jarak di HP lalu urut terdekat. Tidak ada: urut nama A–Z tanpa jarak. */
fun urutkanBankSampah(list: List<BankSampahDto>, posisi: Koordinat?): List<BankSampah> =
    if (posisi == null) {
        list.map { it.toDomain() }.sortedBy { it.nama.lowercase() }
    } else {
        list.map { it.toDomain(jarakKm(posisi, it.lat, it.lng)) }.sortedBy { it.jarakKm }
    }
