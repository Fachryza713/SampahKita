package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.repository.KategoriRepository
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

// Kategori dan harga sampah versi data palsu (disimpan di memori, hilang saat aplikasi ditutup).
class FakeKategoriRepository : KategoriRepository {

    /** Harga dasar per kategori (faktor bank = 1,0). */
    private val hargaDasar = MutableStateFlow(DummyData.kategori)

    /** bankSampahId null → harga dasar. */
    override fun kategori(bankSampahId: String?): Flow<List<KategoriSampah>> = hargaDasar.map { list ->
        list.map { it.copy(hargaPerKg = DummyData.hargaDiBank(it.hargaPerKg, bankSampahId)) }
    }

    /** Disimpan sebagai harga dasar sehingga semua Bank Sampah ikut berubah. */
    override suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>) {
        val faktor = bankSampahId.let { DummyData.faktorHargaBank[it] } ?: 1.0
        hargaDasar.update { list ->
            list.map { k -> harga[k.id]?.let { k.copy(hargaPerKg = (it / faktor).roundToLong()) } ?: k }
        }
    }
}
