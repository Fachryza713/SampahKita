import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Kunci rilis: keystore.properties (root proyek) dan folder keystore/ tidak di-commit. Hanya pemilik
// keystore yang bisa membuat APK release bertanda tangan; APK baru hanya bisa menimpa versi lama di HP
// jika ditandatangani keystore yang SAMA. Tanpa file ini debug tetap bisa dibuat, dan release dibuat
// tanpa tanda tangan (tidak bisa dipasang).
val keystoreProperties = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
        .asText.orNull?.let { load(StringReader(it)) }
}
val kolomKeystore = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val kolomKeystoreKosong = kolomKeystore.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
val punyaKeystoreRelease = kolomKeystoreKosong.isEmpty()
if (!punyaKeystoreRelease && gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }) {
    logger.warn(
        "PERINGATAN: keystore.properties tidak ada atau kosong (${kolomKeystoreKosong.joinToString()}). " +
            "APK release TIDAK ditandatangani dan tidak bisa dipasang.",
    )
}

// google-services.json tidak di-commit (repo publik). Tanpa file ini plugin dilewati,
// Firebase tidak terinisialisasi, dan aplikasi otomatis memakai data palsu (lihat AppContainer).
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "com.sampahkita.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.sampahkita.app"
        minSdk = 26
        targetSdk = 37
        // Setiap rilis: versionCode WAJIB naik (1, 2, 3, ...) agar bisa menimpa versi lama;
        // versionName bebas ("1.0", "1.1", ...) dan tampil di Profil → Versi aplikasi.
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (punyaKeystoreRelease) {
            create("release") {
                // Path relatif terhadap folder app/, contoh ../keystore/sampahkita-release.jks.
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (punyaKeystoreRelease) signingConfig = signingConfigs.getByName("release")
            // R8: kode & resource yang tidak terpakai dibuang, sisanya diperkecil dan diobfuskasi.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true // BuildConfig.DEBUG untuk tombol "Isi Data Awal"
    }
}

composeCompiler {
    // Model domain & koleksi read-only dianggap stabil agar composable bisa di-skip.
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging) // dipakai di fitur 20 (notifikasi)
    implementation(libs.kotlinx.coroutines.play.services)
    // Login Google: Credential Manager + Sign in with Google → ID token untuk Firebase Auth.
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // Foto profil: orientasi EXIF untuk JPG/PNG di Android 8.x (Android 9+ pakai ImageDecoder).
    implementation(libs.androidx.exifinterface)
    // QR tiket setor: ZXing membuat QR di HP nasabah; CameraX + ML Kit (bundled, tanpa Google Play
    // Services) memindainya di HP petugas.
    implementation(libs.zxing.core)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    // Peta Bank Sampah: MapLibre Native + style OpenFreeMap (data OpenStreetMap), tanpa Google Maps.
    implementation(libs.maplibre.android.sdk)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
