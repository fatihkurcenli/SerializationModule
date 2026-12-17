plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(25)
    sourceSets.named("main") {
        // JVM demosu aynı modelleri ve AppJson'u derler. Android kodu ve AAR'lar classpath'e girmez.
        kotlin.srcDirs(
            rootProject.file("core/serialization/src/main/java"),
            rootProject.file("core/navigator/src/main/java"),
            rootProject.file("feature/todos/src/main/java"),
        )
        kotlin.include(
            "com/autumnsun/comparison/**",
            "com/autumnsun/serialization/JsonExtensions.kt",
            "com/autumnsun/serialization/BigDecimalSerializer.kt",
            "com/autumnsun/navigator/model/UserProfile.kt",
            "com/autumnsun/feature/todos/data/model/Todo.kt",
            "com/autumnsun/feature/todos/data/model/TodosResponse.kt",
        )
    }
}

dependencies {
    implementation(libs.gson)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("comparisonDemo") {
    group = "verification"
    description = "Prints Kotlinx Serialization and Gson contract differences side by side."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.autumnsun.comparison.ComparisonDemoKt")
}

tasks.register<JavaExec>("benchmark") {
    group = "verification"
    description = "Measures steady-state JSON encode and decode and emits CSV samples."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.autumnsun.comparison.SerializationBenchmarkKt")
    minHeapSize = "512m"
    maxHeapSize = "512m"
    jvmArgs("-XX:+UseG1GC")
}
