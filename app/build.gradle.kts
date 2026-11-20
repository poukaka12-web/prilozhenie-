plugins {
    id("com.android.application")
}

android {
    namespace = "lv.porcija.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "lv.porcija.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // keep the big offline product database uncompressed-friendly
    androidResources { noCompress += listOf("json") }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    // Google's ready-made barcode scanner screen (works offline once installed)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
