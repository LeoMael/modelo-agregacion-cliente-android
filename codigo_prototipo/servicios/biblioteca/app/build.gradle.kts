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
    namespace = "edu.ejemplo.servicio.biblioteca"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.ejemplo.servicio.biblioteca"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        // Huella SHA-256 del certificado del núcleo, publicada en el contrato (contrato §10).
        buildConfigField("String", "HUELLA_NUCLEO", "\"D7:23:A6:41:3A:25:97:05:3B:D0:1C:5B:34:1A:53:60:F8:B4:4F:ED:1B:6F:77:1F:A0:0F:BF:D7:BC:56:B2:63\"")
        buildConfigField("String", "URL_SERVIDOR", "\"https://2-25-131-217.sslip.io/biblioteca/\"")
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
