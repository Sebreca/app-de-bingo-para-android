import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val firma = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.bingo.tombola"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.bingo.tombola"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    // Los datos de firma se leen de keystore.properties, que no se sube al repositorio.
    // Sin ese archivo, el APK release se genera sin firmar.
    if (firma.isNotEmpty()) signingConfigs.create("personal") {
        storeFile = rootProject.file(firma.getProperty("storeFile"))
        storePassword = firma.getProperty("storePassword")
        keyAlias = firma.getProperty("keyAlias")
        keyPassword = firma.getProperty("keyPassword")
    }
    buildTypes {
        release { signingConfig = signingConfigs.findByName("personal") }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxParallelForks = 2; it.setForkEvery(1); it.maxHeapSize = "2g"; System.getenv("ROBOLECTRIC_REPO")?.let { u -> it.systemProperty("robolectric.dependency.repo.url", u) } } } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
