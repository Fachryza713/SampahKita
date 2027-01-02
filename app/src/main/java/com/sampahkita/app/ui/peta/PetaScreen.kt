package com.sampahkita.app.ui.peta

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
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
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.sampahkita.app.ui.components.IkonWadah
import com.sampahkita.app.ui.components.InfoKecil
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonKartu
import com.sampahkita.app.ui.components.TombolAksi
import com.sampahkita.app.ui.theme.IkonSampahKita
import com.sampahkita.app.ui.theme.LocalKedalaman
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Tinggi ringkas sementara, hanya dipakai sampai handle dan kartu ringkas selesai diukur. */
private val TINGGI_RINGKAS_AWAL = 200.dp

/** Tinggi sheet daftar saat terbuka, relatif terhadap tinggi layar Peta (sama dengan daftar lama). */
private const val PORSI_TERBUKA = 0.6f

/** Selisih minimal tinggi terbuka dan ringkas agar sheet tetap bisa digeser di layar pendek. */
private val SELISIH_MIN_TERBUKA = 160.dp

/** Geser vertikal minimal (atau fling) untuk melipat / membuka kartu rute. */
private val AMBANG_GESER_KARTU = 24.dp
private const val AMBANG_FLING_KARTU = 1_000f

/**
 * Layar Peta: peta penuh di belakang, kartu rute melayang di atas, dan daftar Bank Sampah sebagai
 * bottom sheet dua posisi. Terbuka = cari, filter, dan daftar lengkap; ringkas = satu kartu per
 * halaman (geser kiri/kanan) yang menyorot marker-nya di peta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetaScreen(
    onSetorKeSini: (bankSampahId: String) -> Unit,
    viewModel: PetaViewModel = viewModel(factory = PetaViewModel.Factory),
) {
    val context = LocalContext.current
    val density = LocalDensity.current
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
    val sheetDetailState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Sheet daftar terbuka saat pertama masuk; posisinya disimpan (rotasi, pindah tab lalu kembali).
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.Expanded)
    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = sheetState,
        snackbarHostState = snackbarHostState,
    )
    // Kartu ringkas: satu halaman per Bank Sampah, urutan dan filter sama dengan daftar penuh.
    val hasil = uiState.dataOrNull()?.hasil.orEmpty()
    val hasilTerbaru by rememberUpdatedState(hasil)
    val pagerState = rememberPagerState(pageCount = { hasil.size })

    // Tinggi ringkas = handle + satu kartu ringkas, diukur (ikut ukuran font / layar).
    var tinggiHandlePx by remember { mutableIntStateOf(0) }
    var tinggiIsiRingkasPx by remember { mutableIntStateOf(0) }
    val tinggiRingkasPx = if (tinggiIsiRingkasPx > 0) {
        tinggiHandlePx + tinggiIsiRingkasPx
    } else {
        with(density) { TINGGI_RINGKAS_AWAL.roundToPx() }
    }
    // Posisi tujuan sheet (berubah begitu jari melewati ambang, sebelum animasi selesai).
    val sheetRingkas = sheetState.targetValue == SheetValue.PartiallyExpanded

    var izinLokasi by remember { mutableStateOf(viewModel.izinLokasiDiberikan()) }
    var tampilkanPenjelasanIzin by rememberSaveable { mutableStateOf(false) }
    var petaGagal by rememberSaveable { mutableStateOf(false) }
    var percobaanPeta by remember { mutableIntStateOf(0) }

    // Buka halaman Pengaturan Android (izin aplikasi atau GPS).
    fun bukaPengaturan(aksi: String, denganPaket: Boolean) {
        val intent = Intent(aksi).apply {
            if (denganPaket) data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    // Pesan di bawah layar yang punya tombol, mis. "Nyalakan" GPS.
    fun pesanDenganAksi(pesan: String, aksi: String, onAksi: () -> Unit) {
        scope.launch {
            val hasilSnackbar = snackbarHostState.showSnackbar(pesan, actionLabel = aksi, duration = SnackbarDuration.Long)
            if (hasilSnackbar == SnackbarResult.ActionPerformed) onAksi()
        }
    }

    val izinLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { hasilIzin ->
        izinLokasi = hasilIzin.values.any { it }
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

    // Buka atau ringkas panel daftar.
    fun aturSheet(terbuka: Boolean) {
        scope.launch { if (terbuka) sheetState.expand() else sheetState.partialExpand() }
    }

    /** Kartu diketuk (daftar penuh / ringkas): kamera ke lokasinya, marker disorot, detail terbuka. */
    fun bukaDetail(bankId: String) {
        val bank = uiState.dataOrNull()?.semua?.firstOrNull { it.bank.id == bankId }?.bank ?: return
        viewModel.pilih(bankId)
        kontrolPeta.fokus(bank.lat, bank.lng)
    }

    /** "Petunjuk arah" di kartu ringkas: buka detail dan langsung minta rute (mode terakhir). */
    fun petunjukArah(bankId: String) {
        val kendala = viewModel.mintaRute(bankId, viewModel.modeRuteTerakhir)
        if (kendala == null) {
            // Kamera menyusul ke seluruh garis begitu rute dimuat.
            viewModel.pilih(bankId)
        } else {
            bukaDetail(bankId)
            tanganiKendala(kendala)
        }
    }

    /** Marker diketuk: sheet turun ke ringkas dan kartu ringkas lompat ke Bank Sampah itu. */
    fun ketukPenanda(bankId: String) {
        val indeks = hasilTerbaru.indexOfFirst { it.bank.id == bankId }
        if (indeks < 0) {
            // Tersaring pencarian/filter sehingga tidak ada kartunya: langsung buka detail.
            bukaDetail(bankId)
            return
        }
        val bank = hasilTerbaru[indeks].bank
        viewModel.sorot(bankId)
        kontrolPeta.tertutupBawahPx = tinggiRingkasPx
        kontrolPeta.fokus(bank.lat, bank.lng)
        aturSheet(terbuka = false)
        scope.launch { pagerState.animateScrollToPage(indeks) }
    }

    // Tutup detail dengan animasi, baru jalankan [lalu].
    fun tutupSheetDetail(lalu: () -> Unit = {}) {
        scope.launch { sheetDetailState.hide() }.invokeOnCompletion {
            viewModel.tutupDetail()
            lalu()
        }
    }

    // Rute selesai dimuat (atau garis cadangan): kamera menampilkan seluruh garis.
    val garisRute = uiState.dataOrNull()?.rute?.garis
    LaunchedEffect(garisRute) {
        garisRute?.let { kontrolPeta.tampilkanSemua(it.titik) }
    }

    // Sheet menuju ringkas: kartu ringkas menampilkan Bank Sampah yang sedang disorot (mis. tujuan
    // rute). Setelah itu setiap halaman yang digeser menyorot marker-nya dan kamera ikut bergerak.
    LaunchedEffect(sheetRingkas) {
        if (!sheetRingkas) return@LaunchedEffect
        val indeks = hasilTerbaru.indexOfFirst { it.bank.id == viewModel.terpilihId }
        if (indeks >= 0) {
            if (pagerState.currentPage != indeks) pagerState.scrollToPage(indeks)
        } else {
            hasilTerbaru.getOrNull(pagerState.currentPage)?.let { viewModel.sorot(it.bank.id) }
        }
        snapshotFlow { pagerState.settledPage }.collect { halaman ->
            val item = hasilTerbaru.getOrNull(halaman) ?: return@collect
            if (item.bank.id != viewModel.terpilihId) {
                viewModel.sorot(item.bank.id)
                kontrolPeta.fokus(item.bank.lat, item.bank.lng)
            }
        }
    }

    // Back saat daftar terbuka: turunkan ke ringkas dulu, baru keluar layar pada back berikutnya.
    BackHandler(enabled = sheetState.targetValue == SheetValue.Expanded) { aturSheet(terbuka = false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tinggiLayarPx = constraints.maxHeight
        val tinggiRingkas = with(density) { tinggiRingkasPx.toDp() }
        val tinggiTerbuka = maxOf(maxHeight * PORSI_TERBUKA, minOf(tinggiRingkas + SELISIH_MIN_TERBUKA, maxHeight))
        val tinggiTerbukaPx = with(density) { tinggiTerbuka.roundToPx() }

        /** Tinggi sheet yang sedang terlihat (px); mengikuti jari saat sheet digeser. */
        fun tinggiSheetTerlihatPx(): Int {
            val atasSheet = posisiAtasSheet(sheetState)
                ?: return if (sheetState.currentValue == SheetValue.Expanded) tinggiTerbukaPx else tinggiRingkasPx
            return (tinggiLayarPx - atasSheet).roundToInt().coerceAtLeast(0)
        }

        /** 0 = ringkas, 1 = terbuka. */
        fun progresTerbuka(): Float {
            val rentang = tinggiTerbukaPx - tinggiRingkasPx
            if (rentang <= 0) return 1f
            return ((tinggiSheetTerlihatPx() - tinggiRingkasPx).toFloat() / rentang).coerceIn(0f, 1f)
        }

        // Daftar penuh hanya disusun saat sheet tidak diam di posisi ringkas.
        val tampilkanDaftar by remember(tinggiLayarPx, tinggiRingkasPx, tinggiTerbukaPx) {
            derivedStateOf { sheetState.targetValue == SheetValue.Expanded || progresTerbuka() > 0.01f }
        }

        // Kamera menaruh titik di tengah bagian peta yang tidak tertutup panel.
        val tertutupBawahPx = if (sheetState.targetValue == SheetValue.Expanded) tinggiTerbukaPx else tinggiRingkasPx
        val adaRute = uiState.dataOrNull()?.rute != null
        val tinggiStatusBarPx = WindowInsets.statusBars.getTop(density)
        SideEffect {
            kontrolPeta.tertutupBawahPx = tertutupBawahPx
            // Saat ada rute, tinggi kartu rute diukur langsung oleh kartunya.
            if (!adaRute) kontrolPeta.tertutupAtasPx = tinggiStatusBarPx
        }

        BottomSheetScaffold(
            // Bayangan sheet jangan jatuh ke sudut membulat navigasi bawah.
            modifier = Modifier.clipToBounds(),
            scaffoldState = scaffoldState,
            sheetPeekHeight = tinggiRingkas,
            sheetContainerColor = MaterialTheme.colorScheme.surface,
            sheetContentColor = MaterialTheme.colorScheme.onSurface,
            sheetShadowElevation = 8.dp,
            sheetDragHandle = null,
            snackbarHost = { SnackbarHost(it) },
            sheetContent = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(tinggiTerbuka),
                ) {
                    HandleSheet(
                        terbuka = !sheetRingkas,
                        onClick = { aturSheet(terbuka = sheetRingkas) },
                        modifier = Modifier.onSizeChanged { tinggiHandlePx = it.height },
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        IsiRingkas(
                            uiState = uiState,
                            hasil = hasil,
                            pagerState = pagerState,
                            onBukaDetail = ::bukaDetail,
                            onPetunjukArah = ::petunjukArah,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { tinggiIsiRingkasPx = it.height }
                                .graphicsLayer { alpha = (1f - progresTerbuka() * 2f).coerceIn(0f, 1f) }
                                .then(if (tampilkanDaftar) Modifier.clearAndSetSemantics { } else Modifier),
                        )
                        if (tampilkanDaftar) {
                            DaftarPenuh(
                                uiState = uiState,
                                listState = listState,
                                onQueryChange = viewModel::onQueryChange,
                                onToggleTerdekat = viewModel::toggleTerdekat,
                                onToggleBukaSekarang = viewModel::toggleBukaSekarang,
                                onCobaLagi = viewModel::cobaLagi,
                                onHapusPencarian = viewModel::hapusPencarian,
                                onKartuDiketuk = ::bukaDetail,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = ((progresTerbuka() - 0.5f) * 2f).coerceIn(0f, 1f) },
                            )
                        }
                    }
                }
            },
        ) { _ ->
            Box(Modifier.fillMaxSize()) {
                val state = uiState.dataOrNull() ?: PetaUiState()
                if (petaGagal) {
                    PetaGagal(
                        onCobaLagi = {
                            petaGagal = false
                            percobaanPeta++
                        },
                        // Pesan ditaruh di bagian yang tidak tertutup sheet.
                        modifier = Modifier
                            .fillMaxWidth()
                            .tinggiDari { tinggiLayarPx - tinggiSheetTerlihatPx() },
                    )
                } else {
                    key(percobaanPeta) {
                        PetaBankSampah(
                            penanda = state.penanda,
                            terpilihId = state.terpilihId,
                            lokasiSaya = state.lokasiSaya,
                            garisRute = state.rute?.garis,
                            kontrol = kontrolPeta,
                            onPenandaDiketuk = ::ketukPenanda,
                            onGagalMuat = { petaGagal = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Peta selalu terang: tanpa tirai ini ikon bar status hilang di tema gelap.
                    val tirai = MaterialTheme.colorScheme.surface
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to tirai.copy(alpha = 0.85f),
                                    0.65f to tirai.copy(alpha = 0.7f),
                                    1f to tirai.copy(alpha = 0f),
                                ),
                            )
                            .statusBarsPadding()
                            .height(16.dp),
                    )
                    // Atribusi dan tombol lokasi menempel di atas sheet, ikut naik-turun saat digeser.
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .offset { IntOffset(0, -tinggiSheetTerlihatPx()) }
                            .padding(12.dp),
                    ) {
                        AtribusiPeta(Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        SmallFloatingActionButton(
                            onClick = {
                                val kendala = viewModel.kendalaLokasi()
                                if (kendala == null) viewModel.lokasiSaya()?.let(kontrolPeta::keLokasiSaya) else tanganiKendala(kendala)
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ) {
                            Icon(Icons.Outlined.MyLocation, contentDescription = "Lokasi saya")
                        }
                    }
                }
                state.rute?.let { panel ->
                    PanelRuteKartu(
                        panel = panel,
                        ringkas = state.kartuRuteRingkas,
                        onRingkasChange = viewModel::aturKartuRuteRingkas,
                        onGantiMode = { mode ->
                            // Dari kartu ringkas: kembali penuh; mode yang sama tidak menghitung ulang rute.
                            viewModel.aturKartuRuteRingkas(false)
                            viewModel.gantiModeRute(mode)?.let(::tanganiKendala)
                        },
                        onTutup = viewModel::tutupRute,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            // Selebar sheet maksimal: di layar lebar tombol lokasi di kanan tetap terlihat.
                            .widthIn(max = 640.dp)
                            .onSizeChanged { kontrolPeta.tertutupAtasPx = it.height }
                            .statusBarsPadding()
                            .padding(8.dp),
                    )
                }
            }
        }
    }

    detail?.let { (item, hariIni) ->
        ModalBottomSheet(
            onDismissRequest = viewModel::tutupDetail,
            sheetState = sheetDetailState,
        ) {
            DetailBankSampah(
                item = item,
                hariIni = hariIni,
                onSetorKeSini = { tutupSheetDetail { onSetorKeSini(item.bank.id) } },
                onPetunjukArah = {
                    tutupSheetDetail {
                        val kendala = viewModel.mintaRute(item.bank.id, viewModel.modeRuteTerakhir)
                        if (kendala == null) aturSheet(terbuka = false) else tanganiKendala(kendala)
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

/** Posisi tepi atas sheet dari atas layar Peta (px); null sebelum sheet selesai diukur. */
@OptIn(ExperimentalMaterial3Api::class)
private fun posisiAtasSheet(sheetState: SheetState): Float? =
    runCatching { sheetState.requireOffset() }.getOrNull()?.takeUnless { it.isNaN() }

/** Tinggi elemen = [tinggiPx], dibaca saat layout sehingga tidak memicu rekomposisi saat sheet digeser. */
private fun Modifier.tinggiDari(tinggiPx: () -> Int): Modifier = layout { measurable, constraints ->
    val tinggi = tinggiPx().coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = tinggi, maxHeight = tinggi))
    layout(placeable.width, tinggi) { placeable.place(0, 0) }
}

/** Pegangan sheet daftar: geser atau ketuk untuk membuka / meringkas. Area sentuh 48dp. */
@Composable
private fun HandleSheet(terbuka: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                onClickLabel = if (terbuka) "Ringkas daftar" else "Buka daftar",
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "Pegangan daftar Bank Sampah"
                stateDescription = if (terbuka) "Terbuka" else "Ringkas"
            },
    ) {
        Box(
            Modifier
                .size(width = 32.dp, height = 4.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

/** Isi sheet saat ringkas: satu kartu per halaman, tepi kartu berikutnya mengintip di kanan. */
@Composable
private fun IsiRingkas(
    uiState: UiState<PetaUiState>,
    hasil: List<BankSampahItem>,
    pagerState: PagerState,
    onBukaDetail: (String) -> Unit,
    onPetunjukArah: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.padding(bottom = 16.dp)) {
        when {
            uiState is UiState.Loading -> SkeletonKartu(120.dp, Modifier.padding(horizontal = 16.dp))
            uiState is UiState.Error -> PesanRingkas(Icons.Outlined.CloudOff, "Daftar Bank Sampah gagal dimuat. Buka daftar untuk mencoba lagi.")
            uiState is UiState.Empty -> PesanRingkas(Icons.Outlined.Storefront, "Belum ada Bank Sampah.")
            hasil.isEmpty() -> PesanRingkas(Icons.Outlined.SearchOff, "Bank Sampah tidak ditemukan. Buka daftar untuk mengubah pencarian.")
            else -> HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(start = 16.dp, end = 40.dp),
                pageSpacing = 8.dp,
                verticalAlignment = Alignment.Top,
                key = { hasil[it].bank.id },
                modifier = Modifier.fillMaxWidth(),
            ) { halaman ->
                val item = hasil[halaman]
                KartuRingkas(
                    item = item,
                    onClick = { onBukaDetail(item.bank.id) },
                    onPetunjukArah = { onPetunjukArah(item.bank.id) },
                    // Setor dari kartu ringkas membuka detail dulu, bukan langsung ke QR.
                    onSetorKeSini = { onBukaDetail(item.bank.id) },
                )
            }
        }
    }
}

// Satu baris ikon dan pesan saat panel ringkas tidak punya kartu untuk ditampilkan.
@Composable
private fun PesanRingkas(ikon: ImageVector, teks: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp),
    ) {
        Icon(ikon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            text = teks,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Kartu ringkas: nama, status, alamat 1 baris, jarak, lalu "Petunjuk arah" dan "Setor ke sini". */
@Composable
private fun KartuRingkas(
    item: BankSampahItem,
    onClick: () -> Unit,
    onPetunjukArah: () -> Unit,
    onSetorKeSini: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bank = item.bank
    val info = listOfNotNull(bank.jarakKm?.let(::formatJarak), item.status.keterangan)
        .joinToString(" · ")
        .ifEmpty { "Jarak belum diketahui" }
    Kartu(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IkonBank(40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = bank.nama,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        BadgeStatusBank(item.status.status)
                    }
                    Text(
                        text = bank.alamat,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (bank.jarakKm != null) Icons.Outlined.NearMe else Icons.Outlined.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = info,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPetunjukArah,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Petunjuk arah ke ${bank.nama}" },
                ) {
                    Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Petunjuk arah", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onSetorKeSini,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Setor ke ${bank.nama}" },
                ) {
                    Icon(IkonSampahKita.Setor, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Setor ke sini", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Isi sheet saat terbuka: kolom cari, filter, dan daftar semua Bank Sampah. */
@Composable
private fun DaftarPenuh(
    uiState: UiState<PetaUiState>,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onToggleTerdekat: () -> Unit,
    onToggleBukaSekarang: () -> Unit,
    onCobaLagi: () -> Unit,
    onHapusPencarian: () -> Unit,
    onKartuDiketuk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = uiState.dataOrNull() ?: PetaUiState()
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(contentType = "cari") {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Cari Bank Sampah") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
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
                FilterChipSederhana("Terdekat", state.filterTerdekat, onToggleTerdekat)
                FilterChipSederhana("Buka Sekarang", state.filterBukaSekarang, onToggleBukaSekarang)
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
                ErrorState(uiState.pesan, onCobaLagi)
            }
            is UiState.Success -> {
                val hasil = state.hasil
                if (hasil.isEmpty()) {
                    item(contentType = "status") {
                        EmptyState(
                            ikon = Icons.Outlined.SearchOff,
                            judul = "Bank Sampah tidak ditemukan",
                            deskripsi = "Coba kata kunci lain atau matikan filter \"Buka Sekarang\".",
                            tombolAksi = TombolAksi("Hapus pencarian", onHapusPencarian),
                        )
                    }
                } else {
                    items(hasil, key = { it.bank.id }, contentType = { "bankSampah" }) { item ->
                        BankSampahCard(
                            item = item,
                            terpilih = item.bank.id == state.terpilihId,
                            onClick = { onKartuDiketuk(item.bank.id) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Pengganti peta saat style gagal dimuat (offline / server peta sibuk). Daftar tetap berfungsi. */
@Composable
private fun PetaGagal(onCobaLagi: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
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

/**
 * Ringkasan rute di atas peta. Penuh: tujuan, jarak, waktu, tombol tutup, dan chip mode.
 * Ringkas: hanya chip mode. Geser ke atas untuk meringkas, ke bawah (atau ketuk chip) untuk membuka.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelRuteKartu(
    panel: PanelRute,
    ringkas: Boolean,
    onRingkasChange: (Boolean) -> Unit,
    onGantiMode: (ModeRute) -> Unit,
    onTutup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambangPx = with(LocalDensity.current) { AMBANG_GESER_KARTU.toPx() }
    val ringkasTerbaru by rememberUpdatedState(ringkas)
    val onRingkasTerbaru by rememberUpdatedState(onRingkasChange)
    var geser by remember { mutableFloatStateOf(0f) }
    val stateGeser = rememberDraggableState { delta -> geser += delta }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .draggable(
                state = stateGeser,
                orientation = Orientation.Vertical,
                onDragStarted = { geser = 0f },
                onDragStopped = { kecepatan ->
                    val keAtas = geser < -ambangPx || kecepatan < -AMBANG_FLING_KARTU
                    val keBawah = geser > ambangPx || kecepatan > AMBANG_FLING_KARTU
                    if (keAtas && !ringkasTerbaru) onRingkasTerbaru(true)
                    if (keBawah && ringkasTerbaru) onRingkasTerbaru(false)
                },
            )
            // Pengganti gestur geser untuk pembaca layar.
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(if (ringkas) "Tampilkan detail rute" else "Ringkas kartu rute") {
                        onRingkasChange(!ringkas)
                        true
                    },
                )
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
            AnimatedVisibility(visible = !ringkas) {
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
                    TextButton(
                        onClick = onTutup,
                        modifier = Modifier.semantics { contentDescription = "Tutup rute ke ${panel.namaBank}" },
                    ) { Text("Tutup rute") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeRute.entries.forEach { mode ->
                    FilterChip(
                        selected = panel.mode == mode,
                        onClick = { onGantiMode(mode) },
                        // Saat ringkas chip tetap bisa diketuk untuk membuka kartu.
                        enabled = ringkas || !panel.memuat,
                        label = { Text(mode.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == ModeRute.MOTOR) Icons.Outlined.TwoWheeler else Icons.AutoMirrored.Outlined.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.semantics { contentDescription = "Rute ${mode.label}" },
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

// Tombol filter yang bisa dinyalakan dan dimatikan.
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
        modifier = Modifier.semantics { contentDescription = "Filter $label" },
    )
}

/** Ikon toko dalam lingkaran, dipakai kartu daftar dan kartu ringkas. */
@Composable
private fun IkonBank(ukuran: Dp) {
    IkonWadah(
        ikon = Icons.Outlined.Storefront,
        latar = MaterialTheme.colorScheme.secondaryContainer,
        warna = MaterialTheme.colorScheme.onSecondaryContainer,
        ukuran = ukuran,
    )
}

// Satu Bank Sampah di daftar: nama, alamat, jarak, dan status buka.
@Composable
private fun BankSampahCard(
    item: BankSampahItem,
    terpilih: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bank = item.bank
    Kartu(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        warna = if (terpilih) MaterialTheme.colorScheme.secondaryContainer else LocalKedalaman.current.kartu,
    ) {
        Row(Modifier.padding(16.dp)) {
            IkonBank(44.dp)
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

// Isi panel detail: alamat, jarak, jadwal, kontak, serta tombol setor dan petunjuk arah.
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
            Icon(IkonSampahKita.Setor, contentDescription = null, modifier = Modifier.size(18.dp))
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

// Satu baris detail: ikon, label, dan nilainya.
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
