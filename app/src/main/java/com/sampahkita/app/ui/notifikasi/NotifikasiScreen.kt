package com.sampahkita.app.ui.notifikasi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.IkonWadah
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.MuatLagiSaatDekatAkhir
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonTeks
import com.sampahkita.app.ui.components.TIPE_MUAT_LAGI
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.LocalKedalaman
import com.sampahkita.app.ui.theme.latarHalaman
import com.sampahkita.app.ui.theme.warnaBarAtas
import kotlinx.coroutines.launch

// Halaman Notifikasi: daftar per waktu, tandai dibaca, dan geser untuk menghapus.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotifikasiScreen(
    onKembali: () -> Unit,
    onBuka: (TujuanNotifikasi) -> Unit,
    viewModel: NotifikasiViewModel = viewModel(factory = NotifikasiViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Tombol "Tandai semua dibaca" hanya rekomposisi saat status aktifnya berubah.
    val bisaTandaiSemua by remember {
        derivedStateOf { uiState.dataOrNull()?.let { it.adaBelumDibaca && !it.sedangMenandai } == true }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.pesan.collect { snackbarHostState.showSnackbar(it) }
    }

    val hapusDenganUrungkan: (Notifikasi) -> Unit = hapus@{ n ->
        if (!viewModel.sembunyikan(n.id)) return@hapus
        scope.launch {
            // Snackbar hapus sebelumnya ditutup → notifikasi itu langsung dihapus permanen.
            snackbarHostState.currentSnackbarData?.dismiss()
            var diurungkan = false
            try {
                diurungkan = snackbarHostState.showSnackbar(
                    message = "Notifikasi dihapus",
                    actionLabel = "Urungkan",
                    duration = SnackbarDuration.Short,
                ) == SnackbarResult.ActionPerformed
            } finally {
                // Juga saat layar ditutup ketika Snackbar masih tampil (coroutine dibatalkan).
                if (diurungkan) viewModel.urungkanHapus(n.id) else viewModel.hapus(n.id)
            }
        }
    }

    Scaffold(
        modifier = Modifier.latarHalaman(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBarAtas(),
                title = { Text("Notifikasi") },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::tandaiSemuaDibaca,
                        enabled = bisaTandaiSemua,
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = "Tandai semua dibaca")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                LoadingState {
                    SkeletonTeks(Modifier.fillMaxWidth(0.25f))
                    repeat(6) { SkeletonBaris() }
                }
            },
            kosong = {
                EmptyState(
                    ikon = Icons.Outlined.NotificationsNone,
                    judul = "Belum ada notifikasi",
                    deskripsi = "Kabar setoran dan pencairan saldo akan muncul di sini.",
                )
            },
        ) { state ->
            DaftarNotifikasi(
                state = state,
                onKlik = { n -> viewModel.buka(n)?.let(onBuka) },
                onHapus = hapusDenganUrungkan,
                onMuatLagi = viewModel::muatLagi,
            )
        }
    }
}

// Daftar yang bisa di-scroll; halaman berikutnya dimuat saat mendekati akhir.
@Composable
private fun DaftarNotifikasi(
    state: NotifikasiUiState,
    onKlik: (Notifikasi) -> Unit,
    onHapus: (Notifikasi) -> Unit,
    onMuatLagi: () -> Unit,
) {
    val listState = rememberLazyListState()
    MuatLagiSaatDekatAkhir(listState, state.bisaMuatLagi, onMuatLagi)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        state.kelompok.forEach { kelompok ->
            item(key = "judul-${kelompok.waktu.name}", contentType = "judul") {
                Text(
                    text = kelompok.waktu.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .animateItem()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                )
            }
            items(kelompok.notifikasi, key = { it.id }, contentType = { "notifikasi" }) { n ->
                ItemGeserHapus(
                    onHapus = { onHapus(n) },
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    ItemNotifikasi(
                        n = n,
                        waktu = waktuRelatif(n.dibuat, state.sekarang),
                        onClick = { onKlik(n) },
                    )
                }
            }
        }
        if (state.bisaMuatLagi) {
            // Halaman berikutnya sedang dimuat: baris skeleton, bukan spinner.
            item(key = "muatLagi", contentType = TIPE_MUAT_LAGI) {
                SkeletonBaris(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

/** Geser ke kiri untuk menghapus. */
@Composable
private fun ItemGeserHapus(
    onHapus: () -> Unit,
    modifier: Modifier = Modifier,
    konten: @Composable () -> Unit,
) {
    // Sengaja bukan rememberSwipeToDismissBoxState (rememberSaveable): LazyColumn menyimpan state
    // per key, jadi item yang dipulihkan lewat "Urungkan" akan kembali dalam posisi terhapus.
    val ambang = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, ambang) }
    val hapusTerbaru by rememberUpdatedState(onHapus)
    // Lambda harus stabil: SwipeToDismissBox memakainya sebagai kunci LaunchedEffect, jadi
    // lambda baru tiap rekomposisi (mis. selama animasi keluar) memanggil onDismiss berulang.
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember { { hapusTerbaru() } }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = onDismiss,
        backgroundContent = {
            // Hanya saat digeser: sudut kartu membulat, jadi latar merah akan mengintip di tepinya.
            if (state.dismissDirection == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Hapus",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        konten()
    }
}

// Satu kartu notifikasi; latarnya kehijauan jika belum dibaca.
@Composable
private fun ItemNotifikasi(n: Notifikasi, waktu: String, onClick: () -> Unit) {
    val warna = MaterialTheme.colorScheme
    // Latar penuh (tidak transparan) agar latar merah "hapus" tidak tembus.
    val kartu = LocalKedalaman.current.kartu
    val latar = if (n.dibaca) kartu else warna.primaryContainer.copy(alpha = 0.4f).compositeOver(kartu)
    Kartu(onClick = onClick, warna = latar, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(12.dp)) {
            IkonWadah(ikonTipe(n.tipe), latar = warna.secondaryContainer, warna = warna.onSecondaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = n.judul,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (n.dibaca) FontWeight.Medium else FontWeight.Bold,
                    color = warna.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = n.isi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = warna.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = waktu,
                    style = MaterialTheme.typography.labelSmall,
                    color = warna.onSurfaceVariant,
                )
            }
            if (!n.dibaca) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(warna.primary)
                        .semantics { contentDescription = "Belum dibaca" },
                )
            }
        }
    }
}

// Ikon sesuai jenis notifikasi.
private fun ikonTipe(tipe: TipeNotifikasi): ImageVector = when (tipe) {
    TipeNotifikasi.SETOR -> Icons.Outlined.Recycling
    TipeNotifikasi.PENCAIRAN -> IkonSampahKita.Pencairan
    TipeNotifikasi.TIKET -> Icons.Outlined.QrCode2
    TipeNotifikasi.INFO -> Icons.Outlined.Info
}
