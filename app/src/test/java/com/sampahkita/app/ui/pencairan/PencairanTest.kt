package com.sampahkita.app.ui.pencairan

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.fake.FakeTransaksiRepository
import com.sampahkita.app.data.model.StatusTransaksi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class PencairanTest {

    @Test
    fun validasiNominal() {
        assertNotNull(validasiNominal(null, 45_500))
        assertNotNull(validasiNominal(0, 45_500))
        assertNotNull(validasiNominal(MIN_PENCAIRAN - 1, 45_500)) // di bawah minimal
        assertNotNull(validasiNominal(45_501, 45_500)) // melebihi saldo
        assertNull(validasiNominal(MIN_PENCAIRAN, 45_500))
        assertNull(validasiNominal(45_500, 45_500))
    }

    @Test
    fun saldoTersediaDikurangiPengajuanMenunggu() = runBlocking {
        val repo = FakeTransaksiRepository(sekarang = { LocalDateTime.of(2026, 11, 20, 23, 30) })
        repo.ajukan(DummyData.nasabah, 25_000, DummyData.bankSampah.first())
        val pencairan = repo.pengajuanSaya(DummyData.nasabah.id).first()
        val menunggu = repo.pengajuanMenunggu(DummyData.nasabah.id).first()
        val state = PencairanUiState(saldo = 45_500, pengajuan = pencairan, menunggu = menunggu)

        assertEquals(StatusTransaksi.MENUNGGU_VALIDASI, pencairan.first().status) // terbaru di atas
        assertEquals(25_000L, state.sedangDiajukan)
        assertEquals(20_500L, state.saldoTersedia)
    }
}
