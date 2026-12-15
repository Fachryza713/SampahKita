package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.repository.BankSampahRepository
import com.sampahkita.app.data.repository.urutkanBankSampah
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * Bank Sampah dari [DummyData] di memori. Jarak dihitung dari [lokasi] HP seperti versi Firestore.
 * @param lokasi null = tidak ada lokasi (unit test): urut nama A–Z.
 */
class FakeBankSampahRepository(
    private val lokasi: StateFlow<Koordinat?> = MutableStateFlow(null),
) : BankSampahRepository {

    private val data = MutableStateFlow(DummyData.bankSampah)

    override fun bankSampah(): Flow<List<BankSampah>> =
        combine(data, lokasi) { list, posisi -> urutkanBankSampah(list, posisi) }

    override suspend fun aturTutupHariIni(bankSampahId: String, tutup: Boolean, tanggal: LocalDate) {
        data.update { list ->
            list.map {
                if (it.id == bankSampahId) it.copy(tutupHariIni = tutup, tutupTanggal = tanggal.takeIf { tutup }) else it
            }
        }
    }
}
