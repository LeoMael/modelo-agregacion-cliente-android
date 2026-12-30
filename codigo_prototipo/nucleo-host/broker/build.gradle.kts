plugins {
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":protocolo"))
    implementation(project(":registro"))
}
