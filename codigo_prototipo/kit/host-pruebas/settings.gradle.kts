// Aplicación anfitriona de pruebas del kit: simula el lado del núcleo con datos ficticios.
// Build independiente: no usa código del núcleo ni de los servicios.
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

rootProject.name = "host-pruebas"
include(":app")
