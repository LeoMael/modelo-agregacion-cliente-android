// El complemento de Android se agrega al classpath solo si se compila la aplicación;
// con -PsoloJvm=true se compilan y prueban únicamente los módulos de lógica (sin el SDK de Android).
buildscript {
    if (providers.gradleProperty("soloJvm").orNull != "true") {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("com.android.tools.build:gradle:${providers.gradleProperty("versionAgp").get()}")
        }
    }
}

// Los complementos de Kotlin se declaran aquí sin aplicarse, para que todos los módulos usen la misma versión.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Configuración común de los módulos Kotlin puros.
val junitJupiter = libs.junit.jupiter
val junitLauncher = libs.junit.launcher

subprojects {
    if (name == "app") return@subprojects
    apply(plugin = "org.jetbrains.kotlin.jvm")
    // Bytecode Java 17: lo consume la aplicación Android.
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
    dependencies {
        "testImplementation"(junitJupiter)
        "testRuntimeOnly"(junitLauncher)
    }
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging { events("passed", "failed", "skipped") }
    }
}
