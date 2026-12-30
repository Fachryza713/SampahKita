package com.sampahkita.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.sampahkita.app.R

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
