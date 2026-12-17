// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    dependencies {
        // AGP 9 built-in Kotlin varsayılan olarak KGP 2.2.10 kullanır. kotlinx-serialization 1.13.0
        // Kotlin 2.4.x tabanlı olduğu için KGP'yi serialization plugin'i ile aynı sürüme sabitliyoruz.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
