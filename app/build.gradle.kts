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

    // keep the big offline product database uncompressed-friendly
    androidResources { noCompress += listOf("json") }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    // Google's ready-made barcode scanner screen (works offline once installed)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
