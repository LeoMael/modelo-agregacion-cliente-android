plugins {
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":protocolo"))
    // Solo en pruebas: verifica que el validador en Kotlin coincide con el esquema JSON del contrato.
    testImplementation(libs.json.schema.validator)
}
