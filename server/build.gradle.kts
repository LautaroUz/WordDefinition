import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.JVM_11
}

dependencies {
    api(project(":game"))
    // GameHost exposes a StateFlow.
    api(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.websockets)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.websockets)
}

application {
    mainClass = "worddefinition.server.MainKt"
}

tasks.named<JavaExec>("run") {
    dependsOn(":webBuild")
    args(
        rootProject.file("web/dist").absolutePath,
        rootProject.file("decks").absolutePath,
        providers.gradleProperty("deck").getOrElse("en"),
    )
    // Lets the host commands be typed in the terminal.
    standardInput = System.`in`
}

tasks.test {
    useJUnitPlatform()
    val decks = rootProject.file("decks")
    inputs.dir(decks)
    systemProperty("decksDir", decks.absolutePath)
    val fixtures = rootProject.file("fixtures")
    inputs.dir(fixtures)
    systemProperty("fixturesDir", fixtures.absolutePath)
}
