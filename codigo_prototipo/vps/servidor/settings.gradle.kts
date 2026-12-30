// Servidor simulado del VPS: build independiente (Kotlin + Ktor).
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "servidor-simulado"
