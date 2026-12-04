plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.wiiuupload"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.wiiuupload"
        minSdk = 29          // Android 10+: salva em Pictures/ sem pedir permissão de armazenamento
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    // As páginas e as tabelas de jogos são as MESMAS do servidor Python (nada duplicado no repositório).
    sourceSets["main"].assets.srcDirs("../../layout-estatico", "../../dados")
    androidResources { ignoreAssetsPattern = "!*.md:!previa" }
}

dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
}
