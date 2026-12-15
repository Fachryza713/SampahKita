package com.sampahkita.app.ui.peta

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.lokasi.LokasiProvider
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.tutupPada
import com.sampahkita.app.data.rute.ModeRute
import com.sampahkita.app.domain.jadwalMingguan
import com.sampahkita.app.domain.teks
import com.sampahkita.app.ui.common.UiState
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatJarak
import com.sampahkita.app.ui.components.BadgeStatusBank
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.ErrorState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.TombolAksi
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Item di atas kartu Bank Sampah dalam LazyColumn: kolom cari dan baris filter. */
private const val JUMLAH_ITEM_KEPALA = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetaScreen(
    onSetorKeSini: (bankSampahId: String) -> Unit,
    viewModel: PetaViewModel = viewModel(factory = PetaViewModel.Factory),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Sheet detail hanya ikut rekomposisi saat isinya berubah, bukan saat mengetik.
    val detail by remember {
        derivedStateOf {
            uiState.dataOrNull()?.takeIf { it.detailTerbuka }?.let { s -> s.terpilih?.let { it to s.hariIni } }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val kontrolPeta = remember { KontrolPeta() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var izinLokasi by remember { mutableStateOf(viewModel.izinLokasiDiberikan()) }
    var tampilkanPenjelasanIzin by rememberSaveable { mutableStateOf(false) }
    var petaGagal by rememberSaveable { mutableStateOf(false) }
    var percobaanPeta by remember { mutableIntStateOf(0) }

    fun bukaPengaturan(aksi: String, denganPaket: Boolean) {
        val intent = Intent(aksi).apply {
            if (denganPaket) data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun pesanDenganAksi(pesan: String, aksi: String, onAksi: () -> Unit) {
        scope.launch {
            val hasil = snackbarHostState.showSnackbar(pesan, actionLabel = aksi, duration = SnackbarDuration.Long)
            if (hasil == SnackbarResult.ActionPerformed) onAksi()
        }
    }

    val izinLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { hasil ->
        izinLokasi = hasil.values.any { it }
        if (izinLokasi) {
            viewModel.perbaruiLokasi()
        } else {
            pesanDenganAksi("Tanpa izin lokasi, jarak dan rute tidak ditampilkan.", "Pengaturan") {
                bukaPengaturan(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, denganPaket = true)
            }
        }
    }

    /** Lokasi HP belum bisa dipakai: minta izin, minta GPS dinyalakan, atau tunggu sebentar. */
    fun tanganiKendala(kendala: KendalaLokasi) {
        when (kendala) {
            KendalaLokasi.TANPA_IZIN -> tampilkanPenjelasanIzin = true
            KendalaLokasi.LOKASI_MATI -> pesanDenganAksi("Nyalakan lokasi (GPS) HP dulu.", "Nyalakan") {
                bukaPengaturan(Settings.ACTION_LOCATION_SOURCE_SETTINGS, denganPaket = false)
            }
            KendalaLokasi.BELUM_ADA -> scope.launch {
                snackbarHostState.showSnackbar("Mencari lokasi HP… coba lagi sebentar.")
            }
        }
    }

    // Saat L-06 dibuka: jelaskan dulu kenapa lokasi diminta, sekali selama layar ini hidup.
    LaunchedEffect(Unit) {
        if (viewModel.izinLokasiDiberikan()) {
            viewModel.perbaruiLokasi()
        } else if (!viewModel.sudahMintaIzinLokasi) {
            viewModel.tandaiSudahMintaIzin()
            tampilkanPenjelasanIzin = true
        }
    }
    // Izin bisa diberikan lewat Pengaturan lalu kembali ke aplikasi.
    LifecycleResumeEffect(Unit) {
        izinLokasi = viewModel.izinLokasiDiberikan()
        onPauseOrDispose { }
    }
    // Titik biru & jarak mengikuti HP hanya selama layar terlihat.
    LifecycleStartEffect(izinLokasi) {
        if (izinLokasi) viewModel.mulaiPantauLokasi()
        onStopOrDispose { viewModel.berhentiPantauLokasi() }
    }
    LaunchedEffect(Unit) { viewModel.pesan.collect { snackbarHostState.showSnackbar(it) } }

    /** Kartu atau marker diketuk: kamera ke lokasinya, marker disorot, detail terbuka. */
    fun pilihBank(bankId: String, gulirDaftar: Boolean) {
        val s = viewModel.uiState.value.dataOrNull() ?: return
        val bank = s.semua.firstOrNull { it.bank.id == bankId }?.bank ?: return
        viewModel.pilih(bankId)
        kontrolPeta.fokus(bank.lat, bank.lng)
        if (gulirDaftar) {
            val indeks = s.hasil.indexOfFirst { it.bank.id == bankId }
            if (indeks >= 0) scope.launch { listState.animateScrollToItem(JUMLAH_ITEM_KEPALA + indeks) }
        }
    }

    fun tutupSheet(lalu: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            viewModel.tutupDetail()
            lalu()
        }
    }

    // Rute selesai dimuat (atau garis cadangan): kamera menampilkan seluruh garis.
    val garisRute = uiState.dataOrNull()?.rute?.garis
    LaunchedEffect(garisRute) {
        garisRute?.let { kontrolPeta.tampilkanSemua(it.titik) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Peta digambar sampai ke belakang status bar.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val tinggiPeta = maxHeight * 0.4f
            // Dibaca di sini (bukan di PetaScreen) agar perubahan daftar tidak ikut menyusun ulang Scaffold.
            val state = uiState.dataOrNull() ?: PetaUiState()
            val tinggiStatusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(tinggiPeta),
                ) {
                    if (petaGagal) {
                        PetaGagal(onCobaLagi = {
                            petaGagal = false
                            percobaanPeta++
                        })
                    } else {
                        key(percobaanPeta) {
                            PetaBankSampah(
                                penanda = state.penanda,
                                terpilihId = state.terpilihId,
                                lokasiSaya = state.lokasiSaya,
                                garisRute = state.rute?.garis,
                                kontrol = kontrolPeta,
                                onPenandaDiketuk = { pilihBank(it, gulirDaftar = true) },
                                onGagalMuat = { petaGagal = true },
                                // Panel rute menutupi bagian atas peta.
                                paddingAtas = tinggiStatusBar + if (state.rute != null) 112.dp else 0.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                val kendala = viewModel.kendalaLokasi()
                                if (kendala == null) viewModel.lokasiSaya()?.let(kontrolPeta::keLokasiSaya) else tanganiKendala(kendala)
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                        ) {
                            Icon(Icons.Outlined.MyLocation, contentDescription = "Lokasi saya")
                        }
                    }
                    state.rute?.let { panel ->
                        PanelRuteKartu(
                            panel = panel,
                            onGantiMode = { mode -> viewModel.gantiModeRute(mode)?.let(::tanganiKendala) },
                            onTutup = viewModel::tutupRute,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(8.dp),
                        )
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(contentType = "cari") {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChange,
                            placeholder = { Text("Cari Bank Sampah") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian")
                                    }
                                }
                            },
                            singleLine = true,
                            enabled = uiState is UiState.Success,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                    }
                    item(contentType = "filter") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            FilterChipSederhana("Terdekat", state.filterTerdekat, viewModel::toggleTerdekat)
                            FilterChipSederhana("Buka Sekarang", state.filterBukaSekarang, viewModel::toggleBukaSekarang)
                        }
                    }
                    when (uiState) {
                        UiState.Loading -> item(contentType = "status") {
                            LoadingState(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                repeat(3) { SkeletonKartu(96.dp) }
                            }
                        }
                        UiState.Empty -> item(contentType = "status") {
                            EmptyState(
                                ikon = Icons.Outlined.Storefront,
                                judul = "Belum ada Bank Sampah",
                                deskripsi = "Data Bank Sampah belum diisi.",
                            )
                        }
                        is UiState.Error -> item(contentType = "status") {
                            ErrorState((uiState as UiState.Error).pesan, viewModel::cobaLagi)
                        }
                        is UiState.Success -> {
                            val hasil = state.hasil
                            if (hasil.isEmpty()) {
                                item(contentType = "status") {
                                    EmptyState(
                                        ikon = Icons.Outlined.SearchOff,
                                        judul = "Bank Sampah tidak ditemukan",
                                        deskripsi = "Coba kata kunci lain atau matikan filter \"Buka Sekarang\".",
                                        tombolAksi = TombolAksi("Hapus pencarian", viewModel::hapusPencarian),
                                    )
                                }
                            } else {
                                items(hasil, key = { it.bank.id }, contentType = { "bankSampah" }) { item ->
                                    BankSampahCard(
                                        item = item,
                                        terpilih = item.bank.id == state.terpilihId,
                                        onClick = { pilihBank(item.bank.id, gulirDaftar = false) },
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detail?.let { (item, hariIni) ->
        ModalBottomSheet(
            onDismissRequest = viewModel::tutupDetail,
            sheetState = sheetState,
        ) {
            DetailBankSampah(
                item = item,
                hariIni = hariIni,
                onSetorKeSini = { tutupSheet { onSetorKeSini(item.bank.id) } },
                onPetunjukArah = {
                    tutupSheet {
                        val mode = viewModel.uiState.value.dataOrNull()?.rute?.mode ?: ModeRute.MOTOR
                        viewModel.mintaRute(item.bank.id, mode)?.let(::tanganiKendala)
                    }
                },
            )
        }
    }

    if (tampilkanPenjelasanIzin) {
        AlertDialog(
            onDismissRequest = { tampilkanPenjelasanIzin = false },
            icon = { Icon(Icons.Outlined.MyLocation, contentDescription = null) },
            title = { Text("Izinkan akses lokasi?") },
            text = {
                Text(
                    "Lokasi HP dipakai untuk menghitung jarak ke Bank Sampah, mengurutkan yang terdekat, " +
                        "dan menggambar rute di peta. Lokasi tidak dikirim ke server SampahKita.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    tampilkanPenjelasanIzin = false
                    izinLauncher.launch(LokasiProvider.IZIN_LOKASI)
                }) { Text("Izinkan") }
            },
            dismissButton = {
                TextButton(onClick = { tampilkanPenjelasanIzin = false }) { Text("Nanti saja") }
            },
        )
    }
}

/** Pengganti peta saat style gagal dimuat (offline / server peta sibuk). Daftar tetap berfungsi. */
@Composable
private fun PetaGagal(onCobaLagi: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .statusBarsPadding()
            .padding(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Peta tidak bisa dimuat",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Periksa koneksi internet. Daftar Bank Sampah di bawah tetap bisa dipakai.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onCobaLagi) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Coba lagi")
        }
    }
}

/** Ringkasan rute di atas peta: jarak, waktu, mode, dan tombol tutup. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelRuteKartu(
    panel: PanelRute,
    onGantiMode: (ModeRute) -> Unit,
    onTutup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Directions,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = panel.namaBank,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ringkasanRute(panel),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                TextButton(onClick = onTutup) { Text("Tutup rute") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeRute.entries.forEach { mode ->
                    FilterChip(
                        selected = panel.mode == mode,
                        onClick = { onGantiMode(mode) },
                        enabled = !panel.memuat,
                        label = { Text(mode.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == ModeRute.MOTOR) Icons.Outlined.TwoWheeler else Icons.AutoMirrored.Outlined.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
            if (panel.memuat) {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, bottom = 4.dp),
                )
            }
        }
    }
}

/** "5,1 km · 14 menit", "± 4,2 km garis lurus", atau "Memuat rute…". */
private fun ringkasanRute(panel: PanelRute): String {
    val jarak = panel.jarakKm
    return when {
        panel.memuat || jarak == null -> "Memuat rute…"
        panel.garis?.cadangan == true -> "± ${formatJarak(jarak)} garis lurus"
        else -> "${formatJarak(jarak)} · ${panel.menit} menit"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterChipSederhana(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else {
            null
        },
    )
}

@Composable
private fun BankSampahCard(
    item: BankSampahItem,
    terpilih: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bank = item.bank
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (terpilih) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(Modifier.padding(16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = bank.nama,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    BadgeStatusBank(item.status.status)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = bank.alamat,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    bank.jarakKm?.let {
                        InfoKecil(Icons.Outlined.NearMe, formatJarak(it))
                        Spacer(Modifier.width(16.dp))
                    }
                    item.status.keterangan?.let { InfoKecil(Icons.Outlined.AccessTime, it) }
                }
            }
        }
    }
}

@Composable
private fun InfoKecil(icon: ImageVector, teks: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = teks,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DetailBankSampah(
    item: BankSampahItem,
    hariIni: HariOperasional,
    onSetorKeSini: () -> Unit,
    onPetunjukArah: () -> Unit,
) {
    val bank = item.bank
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = bank.nama,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            BadgeStatusBank(item.status.status)
        }
        item.status.keterangan?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        BarisDetail(Icons.Outlined.Place, "Alamat", bank.alamat)
        bank.jarakKm?.let { BarisDetail(Icons.Outlined.NearMe, "Jarak", formatJarak(it)) }
        JadwalOperasional(item, hariIni)
        bank.kontak?.let { BarisDetail(Icons.Outlined.Phone, "Kontak", it) }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onSetorKeSini, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Setor ke sini")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onPetunjukArah, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Petunjuk Arah")
        }
    }
}

/** Jadwal Senin–Minggu, baris hari ini ditebalkan. */
@Composable
private fun JadwalOperasional(item: BankSampahItem, hariIni: HariOperasional) {
    val bank = item.bank
    Row(Modifier.padding(vertical = 6.dp)) {
        Icon(
            imageVector = Icons.Outlined.AccessTime,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Jam operasional (WIB)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            bank.jadwalMingguan().forEach { (hari, jam) ->
                val adalahHariIni = hari == hariIni
                val tebal = if (adalahHariIni) FontWeight.Bold else FontWeight.Normal
                val warna = if (adalahHariIni) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = if (adalahHariIni) "${hari.label} (hari ini)" else hari.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = tebal,
                        color = warna,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = jam?.teks() ?: "Tutup",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = tebal,
                        color = warna,
                    )
                }
            }
            if (bank.tutupPada(LocalDate.now())) {
                Text(
                    text = "Petugas menutup Bank Sampah ini untuk hari ini.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (bank.jamPerkiraan) {
                Text(
                    text = "Jam operasional perkiraan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun BarisDetail(icon: ImageVector, label: String, nilai: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = nilai,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
