// Plantilla de servicio: build Gradle INDEPENDIENTE. No referencia al núcleo ni a otros servicios (I9).
// Para un servicio nuevo: copiar esta carpeta, cambiar el paquete y seguir kit/README.md.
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

rootProject.name = "plantilla-servicio"
include(":app")
