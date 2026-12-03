package com.sampahkita.app.navigation

import com.sampahkita.app.data.dummy.DummyData
import org.junit.Assert.assertEquals
import org.junit.Test

/** Setelah splash langsung ke layar yang tepat, tanpa layar perantara. */
class RuteAwalTest {

    @Test
    fun belumLoginKeLoginSelainItuBerandaSesuaiPeran() {
        assertEquals(Screen.Login.route, ruteAwal(null))
        assertEquals(Screen.Home.route, ruteAwal(DummyData.nasabah))
        assertEquals(Screen.HomePetugas.route, ruteAwal(DummyData.petugas))
    }
}
