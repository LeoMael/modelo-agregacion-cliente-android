import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "edu.ejemplo.lineabase"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.ejemplo.lineabase"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        // Mismo servidor simulado que el modelo.
        buildConfigField("String", "URL_VPS", "\"https://2-25-131-217.sslip.io/\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    // Integración convencional: la aplicación depende de cada módulo de funcionalidad.
    implementation(project(":feature:biblioteca"))
    implementation(project(":feature:calendario"))
    implementation(project(":feature:alquilaya"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
}
