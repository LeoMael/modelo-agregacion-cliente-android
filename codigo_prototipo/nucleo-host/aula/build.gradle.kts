plugins {
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":protocolo"))
    implementation(project(":registro"))
    implementation(project(":broker"))
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
}
