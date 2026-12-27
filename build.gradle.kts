plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// The web client is built here, so both :server:run and :app can depend on it.
val webDir = layout.projectDirectory.dir("web")

val webInstall = tasks.register<Exec>("webInstall") {
    workingDir = webDir.asFile
    commandLine("npm", "ci", "--no-audit", "--no-fund")
    inputs.files(webDir.file("package.json"), webDir.file("package-lock.json"))
    outputs.file(webDir.file("node_modules/.package-lock.json"))
}

tasks.register<Exec>("webBuild") {
    dependsOn(webInstall)
    workingDir = webDir.asFile
    commandLine("npm", "run", "build")
    inputs.dir(webDir.dir("src"))
    inputs.files(
        webDir.file("index.html"),
        webDir.file("package.json"),
        webDir.file("tsconfig.json"),
        webDir.file("vite.config.ts"),
    )
    outputs.dir(webDir.dir("dist"))
}
