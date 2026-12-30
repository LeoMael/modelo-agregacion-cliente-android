import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Clave de firma propia del núcleo: su huella SHA-256 se publica en el contrato (PROTOCOLO §10)
// y la verifican los servicios. Sin firma.properties se usa la clave de depuración (docs/SEGURIDAD.md).
val archivoFirma = rootProject.file("firma.properties")
val firma = Properties().apply { if (archivoFirma.exists()) archivoFirma.inputStream().use { load(it) } }

android {
    namespace = "edu.ejemplo.nucleo"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.ejemplo.nucleo"
        minSdk = 30 // Android 11: la visibilidad de paquetes siempre se aplica (ADR-006, T4)
        targetSdk = 35
        versionCode = 1
        versionName = "0.2.0"
        // URL del servidor simulado (VPS). Cambiar por el dominio real con TLS.
        buildConfigField("String", "URL_VPS", "\"https://2-25-131-217.sslip.io/\"")
    }

    signingConfigs {
        if (archivoFirma.exists()) {
            create("nucleo") {
                storeFile = rootProject.file(firma.getProperty("archivo"))
                storePassword = firma.getProperty("clave")
                keyAlias = firma.getProperty("alias")
                keyPassword = firma.getProperty("clave_alias")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (archivoFirma.exists()) signingConfig = signingConfigs.getByName("nucleo")
        }
        getByName("release") {
            if (archivoFirma.exists()) signingConfig = signingConfigs.getByName("nucleo")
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
    // Elementos del modelo (Kotlin puro)
    implementation(project(":protocolo"))
    implementation(project(":registro"))
    implementation(project(":broker"))
    implementation(project(":eventos"))
    implementation(project(":ciclo-vida"))
    implementation(project(":aula"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
}
