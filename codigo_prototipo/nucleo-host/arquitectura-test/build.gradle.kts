// Pruebas de las reglas del modelo sobre el código del núcleo (instrumento del indicador I4).
dependencies {
    testImplementation(libs.konsist)
}

// Las reglas leen el código de todos los módulos: si cambia cualquier fuente, se vuelven a ejecutar.
tasks.named<Test>("test") {
    inputs.files(
        fileTree(rootDir) {
            include("**/*.kt", "**/*.kts", "**/*.toml")
            exclude("**/build/**", "**/.gradle/**")
        },
    ).withPropertyName("fuentesDelNucleo")
}
