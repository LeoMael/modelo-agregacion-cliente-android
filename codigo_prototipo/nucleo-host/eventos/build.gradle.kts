dependencies {
    api(project(":protocolo"))
    implementation(project(":registro"))
    // Solo en pruebas: verifica que el validador en Kotlin coincide con los esquemas de eventos del contrato.
    testImplementation(libs.json.schema.validator)
}
