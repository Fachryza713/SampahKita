package com.sampahkita.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Modifier tombol stepper (+/−) berat: tampil 36dp, tetapi area sentuhnya tetap 48dp
 * (minimumInteractiveComponentSize memberi ruang 6dp di tiap sisi).
 */
val ModifierTombolStepper: Modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
