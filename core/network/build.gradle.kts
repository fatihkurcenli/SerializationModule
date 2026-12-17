plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.autumnsun.network"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Retrofit converter'ı uygulamanın tek Json konfigürasyonunu (AppJson) kullanır.
    api(project(":core:serialization"))
    // Feature modülleri kendi API arayüzlerini `get<Retrofit>().create()` ile üretir; Retrofit tipi public API'de.
    api(libs.retrofit)
    // networkModule() public bir org.koin.core.module.Module döndürür.
    api(libs.koin.core)

    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
}
