import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release imza bilgileri repoda değil, bilgisayardaki keystore.properties dosyasında (.gitignore'da)
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.reader(Charsets.UTF_8).use { load(it) }
}

// libVLC her işlemci mimarisi için ~25 MB. GitHub için mimari başına ayrı APK çıkar (herkes sadece
// kendi telefonununkini indirir); bölme sadece GitHub APK'ları derlenirken açık, Play AAB'si ve
// emülatördeki debug kurulumu bundan etkilenmez.
val githubApkSplit = gradle.startParameter.taskNames.any {
    it.contains("assembleGithub", ignoreCase = true) || it.equals("assemble", ignoreCase = true)
}

android {
    namespace = "com.celtikarda.galerireels"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.celtikarda.galerireels"
        minSdk = 26
        targetSdk = 37
        versionCode = 39
        versionName = "2.4.3"
    }

    splits {
        abi {
            isEnable = githubApkSplit
            reset()
            // 64-bit ARM: bugünkü telefonların neredeyse hepsi; 32-bit ARM: eski / ucuz telefonlar
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    // İki dağıtım: GitHub APK'sı kendi güncelleme bildirimini yapar; Play sürümünde bu kapalıdır
    // (Play, uygulamanın kendini Play dışından güncellemesine izin vermez) ve internet izni de yoktur.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "UPDATE_CHECK", "true")
        }
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "UPDATE_CHECK", "false")
            // Play her cihaza sadece kendi mimarisinin parçasını gönderir; x86_64 = Chromebook'lar
            if (!githubApkSplit) ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        }
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // keystore.properties yoksa (ör. GitHub'dan indirip derleyen biri) imzasız APK çıkar
            signingConfig = signingConfigs.findByName("release")
            // R8: kullanılmayan kodu atar ve kalanı optimize eder; Compose ekranları belirgin
            // biçimde akıcılaşır (vivo'da kaydırırken geciken kare oranı ölçülerek seçildi)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            // Debug da aynı anahtarla imzalanır; telefondaki sürüm silinmeden debug ↔ release
            // birbirinin üstüne kurulabilir (silmek beğenileri, izlenmeleri götürür)
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    packaging {
        // VLC'nin kütüphanesi 46 MB; sıkıştırılınca APK neredeyse yarıya iniyor (indirmesi hızlı)
        jniLibs.useLegacyPackaging = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.coil.compose)
    implementation(libs.libvlc)
    // libVLC kendi içinde androidx.fragment 1.0.0 getiriyor; Play Console bunu "eski SDK" diye uyarıyor.
    // Güncel sürümü burada belirtince Gradle eskisinin yerine bunu kullanıyor.
    implementation(libs.androidx.fragment)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
