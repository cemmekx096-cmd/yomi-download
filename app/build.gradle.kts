plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "id.yomi.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.yomi.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        // ffmpeg hanya dibuild untuk arm64-v8a; tanpa ini ABI lain crash saat memuat .so
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    packaging {
        // .so tidak dikompres supaya selaras halaman 16 KB
        jniLibs { useLegacyPackaging = false }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

ksp {
    // Skema Room diekspor ke app/schemas (dipakai untuk migrasi nanti)
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    // Ikon tab dan komponen UI baru (Explore, NewReleases, Download, History, dll) ada di set extended.
    implementation("androidx.compose.material:material-icons-extended")
    // @Preview di komponen UI baru.
    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.navigation:navigation-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Sama seperti Aniyomi/Mihon: OkHttp 5 (response.body non-null)
    implementation("com.squareup.okhttp3:okhttp:5.0.0-alpha.14")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Lapisan kompatibel extension Aniyomi: parsing HTML dan layar preferensi sumber
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.preference:preference-ktx:1.2.1")
    // WorkManager: cek episode baru berkala. Sejak 2.9.0 CoroutineWorker ada di work-runtime (ktx kosong).
    implementation("androidx.work:work-runtime:2.9.1")

    // Database (Room 2.6.1: versi stabil lama yang cocok dengan AGP 8.5.2 dan compileSdk 34)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Pemutar video (Media3). Versi ini DUGAAN yang cocok dengan compileSdk 34 dan AGP 8.5.2;
    // bila build gagal dengan pesan "minCompileSdk", kirim lognya, versinya kita turunkan/naikkan.
    // Sengaja TIDAK memakai media3-datasource-okhttp (butuh OkHttp 4, proyek memakai OkHttp 5 alpha).
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    // ffmpeg (FFmpegKitNext 9.0.2, arm64-v8a). AAR diunduh CI ke app/libs/ (tidak di-commit).
    // Tanpa AAR di app/libs build tetap jalan (fileTree kosong), tapi fitur gabung tidak ada.
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
    implementation("com.arthenica:smart-exception-java:0.2.1")

    // Unit test (JVM, jalan di GitHub Actions tanpa perangkat)
    testImplementation("junit:junit:4.13.2")
}
