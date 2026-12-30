// Línea base (O₁): integración CONVENCIONAL. Un único proyecto en el que cada servicio es un
// módulo de funcionalidad compilado dentro de la aplicación (guía de modularización de Android).
// Incorporar o retirar un servicio exige editar este archivo, app/build.gradle.kts y la
// navegación de :app, y volver a compilar: es lo que miden I1, I2 e I3 en O₁.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "linea-base"
include(":app")
include(":core")
include(":feature:biblioteca")
include(":feature:calendario")
include(":feature:alquilaya")
