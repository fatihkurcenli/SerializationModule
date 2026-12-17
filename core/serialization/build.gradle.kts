plugins {
    alias(libs.plugins.android.library)
    // Testlerdeki @Serializable örnek modeller için.
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.autumnsun.serialization"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 26
        // Bu modülü kullanan uygulamanın R8 çalıştırmasına serialization keep kurallarını taşır.
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Public inline extension'lar çağıran modülün içine açıldığı için api olmak zorunda.
    api(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
