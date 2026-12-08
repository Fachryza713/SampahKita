package com.sampahkita.app.navigation

import com.sampahkita.app.data.auth.StatusSesi
import com.sampahkita.app.data.dummy.DummyData
import org.junit.Assert.assertEquals
import org.junit.Test

/** Setelah splash langsung ke layar yang tepat, tanpa layar perantara. */
class RuteAwalTest {

    @Test
    fun belumLoginKeLoginSelainItuBerandaSesuaiPeran() {
        assertEquals(Screen.Login.route, ruteAwal(null))
        assertEquals(Screen.Login.route, ruteAwal(StatusSesi.BelumMasuk))
        assertEquals(Screen.Home.route, ruteAwal(StatusSesi.Masuk(DummyData.nasabah)))
        assertEquals(Screen.HomePetugas.route, ruteAwal(StatusSesi.Masuk(DummyData.petugas)))
    }

    @Test
    fun akunGoogleTanpaProfilKeLengkapiProfil() {
        val status = StatusSesi.PerluLengkapiProfil(uid = "u-1", email = "a@gmail.com", namaGoogle = "A")
        assertEquals(Screen.LengkapiProfil.route, ruteAwal(status))
    }
}
