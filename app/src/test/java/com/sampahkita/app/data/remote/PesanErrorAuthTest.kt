package com.sampahkita.app.data.remote

import com.sampahkita.app.data.auth.AuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Exception Firebase (FirebaseNetworkException, FirebaseAuthInvalid...Exception, dll.) tidak bisa
 * dibuat di unit test JVM karena konstruktornya memanggil android.text.TextUtils.
 * Pemetaannya diuji di emulator: password salah, username tidak terdaftar, mode pesawat.
 */
class PesanErrorAuthTest {

    @Test
    fun pesanAuthExceptionDipakaiApaAdanya() {
        assertEquals("Login Google segera hadir", pesanErrorAuth(AuthException("Login Google segera hadir")))
        assertEquals(PESAN_KREDENSIAL_SALAH, pesanErrorAuth(AuthException(PESAN_KREDENSIAL_SALAH)))
    }

    @Test
    fun errorLainDiteruskanKeToPesanIndonesia() {
        assertNull(pesanErrorAuth(IllegalStateException("?")))
        assertNull(pesanErrorDaftar(IllegalStateException("?")))
        assertNull(pesanErrorUbahPassword(IllegalStateException("?")))
    }
}
