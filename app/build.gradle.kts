plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions her derlemede sürüm numarasını artırır (çalıştırma numarası). Yerelde 1.
val buildNumber = (System.getenv("AKIS_BUILD") ?: "1").toInt()
val updateRepo = (project.findProperty("akis.updateRepo") as String?) ?: "yusufcache-ops/akis"

android {
    namespace = "com.lexi.akis"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lexi.akis"
        minSdk = 29
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
        // WebRTC yerel kitaplığı yalnızca 64 bit ARM telefonlar için (APK küçük kalsın)
        ndk { abiFilters += "arm64-v8a" }
    }

    // Güncellemenin üzerine kurulabilmesi için her sürüm aynı anahtarla imzalanmalı.
    // Anahtar GitHub'da secret'tan gelir; yoksa (yerel derleme) debug anahtarı kullanılır.
    val keystorePath = System.getenv("AKIS_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("akis") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("AKIS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("AKIS_KEY_ALIAS")
                keyPassword = System.getenv("AKIS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("akis") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    // Yayın: WebRTC (WHIP ile Eggarcade'e)
    implementation("io.getstream:stream-webrtc-android:1.3.9")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // birim testlerinde gerçek JSON ayrıştırma
}
