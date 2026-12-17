plugins {
    alias(libs.plugins.android.library)
    // Todo / TodosResponse için serializer'ları derleme zamanında üretir (Todo.serializer() vb.).
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.autumnsun.feature.todos"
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

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(project(":core:navigator"))
    implementation(project(":core:network"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    // viewModelOf { } tanımı ve Fragment'taki `by viewModel()` için.
    implementation(libs.koin.android)
    implementation(libs.material)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
