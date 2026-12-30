import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Clave de firma propia del publicador (ver docs/SEGURIDAD.md). Sin firma.properties se usa la de depuración.
val archivoFirma = rootProject.file("firma.properties")
val firma = Properties().apply { if (archivoFirma.exists()) archivoFirma.inputStream().use { load(it) } }

android {
    namespace = "edu.ejemplo.servicio.plantilla"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.ejemplo.servicio.plantilla"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        // Huella SHA-256 del certificado del núcleo, publicada en el contrato (contrato §10).
        buildConfigField("String", "HUELLA_NUCLEO", "\"\"")
        buildConfigField("String", "URL_SERVIDOR", "\"\"")
    }

    signingConfigs {
        if (archivoFirma.exists()) {
            create("publicador") {
                storeFile = rootProject.file(firma.getProperty("archivo"))
                storePassword = firma.getProperty("clave")
                keyAlias = firma.getProperty("alias")
                keyPassword = firma.getProperty("clave_alias")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (archivoFirma.exists()) signingConfig = signingConfigs.getByName("publicador")
        }
        getByName("release") {
            if (archivoFirma.exists()) signingConfig = signingConfigs.getByName("publicador")
        }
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
    // Solo bibliotecas públicas: ninguna dependencia del núcleo (RA1, I9).
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)
}
