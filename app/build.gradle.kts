plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/** Gathers the built web client and the decks into one assets folder. */
abstract class BundleAssets : DefaultTask() {
    @get:InputDirectory
    abstract val web: DirectoryProperty

    @get:InputDirectory
    abstract val decks: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun bundle() {
        files.sync {
            into(output)
            from(web) { into("web") }
            from(decks) { into("decks") }
        }
    }
}

val bundleAssets = tasks.register<BundleAssets>("bundleAssets") {
    dependsOn(":webBuild")
    web = rootProject.layout.projectDirectory.dir("web/dist")
    decks = rootProject.layout.projectDirectory.dir("decks")
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundleAssets, BundleAssets::output)
    }
}

android {
    namespace = "com.lautarouz.worddefinition"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.lautarouz.worddefinition"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":server"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.zxing.core)
    testImplementation(libs.kotlin.test.junit)
}
