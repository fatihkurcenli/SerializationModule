plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.autumnsun.navigator"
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
    // Public @Serializable kontrat modelleri serialization runtime'ını public API'lerinde taşır.
    api(project(":core:serialization"))
    // NavigatorViewModel public bir sınıf; tüketen modüllerin ViewModel tipini görmesi gerekir.
    api(libs.androidx.lifecycle.viewmodel.ktx)
}
