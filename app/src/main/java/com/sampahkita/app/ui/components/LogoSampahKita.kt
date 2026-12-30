package com.sampahkita.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import com.sampahkita.app.R
import com.sampahkita.app.ui.theme.LocalCokelatKardus

/**
 * Logo Daun Kardus dalam lingkaran hijau, warnanya sama di tema terang dan gelap.
 * Tanpa contentDescription karena nama aplikasi selalu tertulis di dekatnya.
 */
@Composable
fun LogoSampahKita(ukuran: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ukuran)
            .background(colorResource(R.color.ikon_latar), CircleShape),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_logo),
            contentDescription = null,
            modifier = Modifier.size(ukuran * 0.6f),
        )
    }
}

/** Tulisan "SampahKita" dua warna di bawah logo: halaman Login dan animasi pembuka. */
@Composable
fun NamaSampahKita(modifier: Modifier = Modifier) {
    Text(
        // Satu Text dua warna supaya TalkBack membacanya sebagai satu nama.
        text = buildAnnotatedString {
            append("Sampah")
            withStyle(SpanStyle(color = LocalCokelatKardus.current)) { append("Kita") }
        },
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}
