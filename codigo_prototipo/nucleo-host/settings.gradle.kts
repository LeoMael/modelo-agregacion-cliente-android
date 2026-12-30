// Núcleo (aplicación base): un build independiente con módulos internos.
// La lógica de los elementos E3–E6 vive en módulos Kotlin puros (sin Android);
// los adaptadores de Android están en :app.
// Para compilar y probar solo la lógica (sin el SDK de Android):  ./gradlew test -PsoloJvm=true

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "nucleo-host"

include(":protocolo", ":registro", ":broker", ":eventos", ":ciclo-vida", ":aula", ":arquitectura-test")

if (providers.gradleProperty("soloJvm").orNull != "true") {
    include(":app")
}
