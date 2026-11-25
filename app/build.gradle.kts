plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "lv.porcija.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "lv.porcija.app"
        minSdk = 26
        targetSdk = 35
        // every GitHub build gets a higher version, so it installs as an update
        val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = 100 + build
        versionName = "1.$build"
    }

    // One permanent key: new versions install OVER the old one and all data stays.
    signingConfigs {
        create("porcija") {
            storeFile = file("porcija.keystore")
            storePassword = "porcija2026"
            keyAlias = "porcija"
            keyPassword = "porcija2026"
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("porcija") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("porcija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    // keep the big offline product database uncompressed-friendly
    // product database is plain JSON: let the APK compress it
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    // Google's ready-made barcode scanner screen (works offline once installed)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.activity:activity:1.9.3")
    // steps from fitness bands / phones via Health Connect
    implementation("androidx.health.connect:connect-client:1.1.0-alpha07")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
