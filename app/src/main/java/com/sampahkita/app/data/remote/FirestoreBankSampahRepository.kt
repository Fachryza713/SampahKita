package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.remote.dto.BankSampahDto
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.urutkanBankSampah
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate

/** @param scope umur aplikasi, untuk membagikan satu listener ke semua layar. */
class FirestoreBankSampahRepository(
    private val db: FirebaseFirestore,
    private val lokasiProvider: LokasiProvider,
    scope: CoroutineScope,
) : BankSampahRepository {

    /** Daftar Bank Sampah jarang berubah: satu listener untuk Beranda, Peta, Katalog, dst. */
    private val semua = ListenerBersama(scope) {
        db.collection(FirestorePaths.BANK_SAMPAH).snapshotFlow()
            .map { snapshot -> snapshot.toObjects<BankSampahDto>().map { it.toDomain() } }
    }

    override fun bankSampah(): Flow<List<BankSampah>> =
        combine(semua.asFlow(), lokasiProvider.lokasi) { list, posisi -> urutkanBankSampah(list, posisi) }
            .onStart { lokasiProvider.perbarui() }

    override suspend fun aturTutupHariIni(bankSampahId: String, tutup: Boolean, tanggal: LocalDate) {
        db.collection(FirestorePaths.BANK_SAMPAH).document(bankSampahId)
            .update(
                mapOf(
                    Field.TUTUP_HARI_INI to tutup,
                    Field.TUTUP_TANGGAL to if (tutup) tanggal.toString() else null,
                ),
            )
            .tungguTulis()
    }
}
