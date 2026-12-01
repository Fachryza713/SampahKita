package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.repository.KategoriRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToLong

class FakeKategoriRepository : KategoriRepository {

    /** Harga dasar per kategori (faktor bank = 1,0). */
    private val hargaDasar = MutableStateFlow(DummyData.kategori)

    override suspend fun getKategori(bankSampahId: String?): List<KategoriSampah> {
        return hargaDasar.value.map { it.copy(hargaPerKg = DummyData.hargaDiBank(it.hargaPerKg, bankSampahId)) }
    }

    override suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>) {
        val faktor = faktor(bankSampahId)
        hargaDasar.update { list ->
            list.map { k -> harga[k.id]?.let { k.copy(hargaPerKg = (it / faktor).roundToLong()) } ?: k }
        }
    }

    private fun faktor(bankSampahId: String?): Double =
        bankSampahId?.let { DummyData.faktorHargaBank[it] } ?: 1.0
}
