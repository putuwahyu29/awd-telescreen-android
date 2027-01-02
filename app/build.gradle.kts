plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.awd.telescreen"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.awd.telescreen"
        // TDLib (io.github.tdlib-android:core) mensyaratkan minSdk 26.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        // Hanya ABI perangkat nyata agar ukuran APK masuk akal (tanpa x86 emulator).
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        // Standar yang sama dengan aplikasi Wahyu lain: ANDROID_KEYSTORE_PATH /
        // ANDROID_KEYSTORE_PASSWORD / ANDROID_KEY_ALIAS / ANDROID_KEY_PASSWORD.
        // Tanpa env lengkap tidak ada signing rilis (CI gagal keras);
        // build lokal jatuh ke kunci debug dan bukan rilis resmi.
        val envPath = System.getenv("ANDROID_KEYSTORE_PATH")
        val envPass = System.getenv("ANDROID_KEYSTORE_PASSWORD")
        val envAlias = System.getenv("ANDROID_KEY_ALIAS")
        val envKeyPass = System.getenv("ANDROID_KEY_PASSWORD")
        if (!envPath.isNullOrBlank() && file(envPath).exists() &&
            !envPass.isNullOrBlank() && !envAlias.isNullOrBlank() && !envKeyPass.isNullOrBlank()
        ) {
            create("release") {
                storeFile = file(envPath)
                storePassword = envPass
                keyAlias = envAlias
                keyPassword = envKeyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Tanpa kunci rilis, build release memakai kunci debug agar tetap
            // bisa dipasang untuk pengujian — itu BUKAN rilis resmi.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            // Packaging modern: .so tanpa kompresi + sejajar halaman 16 KB,
            // dimuat langsung dari APK (extractNativeLibs=false).
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/ASL2.0",
                "META-INF/*.kotlin_module"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.zxing.core)
    implementation(libs.tdlib.core)
    testImplementation(libs.junit)
}
