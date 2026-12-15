package com.sampahkita.app.data.rute

import com.sampahkita.app.data.lokasi.Koordinat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class RuteOsrmTest {

    @Test
    fun bacaRuteGeoJson() {
        // Dipangkas dari balasan asli routing.openstreetmap.de (overview=full&geometries=geojson).
        val json = """
            {"code":"Ok","routes":[{"geometry":{"coordinates":[[110.376959,-7.771138],[110.37,-7.78],[110.359731,-7.8026]],
            "type":"LineString"},"legs":[],"weight":472.3,"duration":4088.3,"distance":5108.2}],"waypoints":[]}
        """.trimIndent()
        val rute = parseRuteOsrm(json)
        assertEquals(3, rute.titik.size)
        // OSRM memakai urutan [lng, lat].
        assertEquals(Koordinat(lat = -7.771138, lng = 110.376959), rute.titik.first())
        assertEquals(5108.2, rute.jarakMeter, 0.001)
        assertEquals(4088.3, rute.durasiDetik, 0.001)
    }

    @Test(expected = IOException::class)
    fun kodeSelainOkDianggapGagal() {
        parseRuteOsrm("""{"code":"NoRoute","message":"Impossible route","routes":[]}""")
    }

    @Test(expected = IOException::class)
    fun tanpaRuteDianggapGagal() {
        parseRuteOsrm("""{"code":"Ok","routes":[]}""")
    }
}
