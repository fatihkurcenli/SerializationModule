plugins {
    alias(libs.plugins.android.application)
}

// Release imza değerleri önce ortam değişkenlerinden (ör. CI), yoksa proje kökündeki .env dosyasından okunur.
// Android Studio kabukta export edilen değişkenleri görmediği için yerelde .env kullanılır; .env git'e girmez.
val dotEnv: Map<String, String> = providers
    .fileContents(rootProject.layout.projectDirectory.file(".env")).asText.orNull.orEmpty()
    .lines()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
    .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }

fun secret(name: String): String? =
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
        ?: dotEnv[name]?.takeIf { it.isNotBlank() }

val releaseStoreFile = secret("RELEASE_STORE_FILE")
val releaseStorePassword = secret("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = secret("RELEASE_KEY_ALIAS")
val releaseKeyPassword = secret("RELEASE_KEY_PASSWORD")
val hasReleaseSigning =
    listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    ).all { it != null }

android {
    namespace = "com.autumnsun.serializationmoduler"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.autumnsun.serializationmoduler"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                // com.autumnsun.**: kendi kodumuz (modeller, üretilen $serializer'lar, fragment'lar) da R8 ile
                // küçültülüp karıştırılır. Serialization'ın release'te keep kurallarıyla çalıştığını bu sayede görürüz.
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**", "com.autumnsun.**")
            }
            isShrinkResources = true
            isMinifyEnabled = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                logger.warn("Release imza değerleri bulunamadı (env veya .env); APK imzasız üretilecek. Bkz. .env.example")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        // BuildConfig.DEBUG: HTTP body loglaması yalnızca debug build'de açılsın diye.
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:navigator"))
    implementation(project(":core:network"))
    implementation(project(":feature:form"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:todos"))

    // startKoin { androidContext(...) } için.
    implementation(libs.koin.android)

    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
