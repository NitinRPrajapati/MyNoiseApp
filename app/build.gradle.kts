import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutlibraries.android)
}

// The release key is described by keystore.properties in the project root, which is never committed:
// storeFile, storePassword, keyAlias, keyPassword. Without that file the release build is unsigned.
val releaseKey: Properties? = providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
    .asText.orNull?.let { text -> Properties().apply { load(text.reader()) } }

android {
    namespace = "com.ahmedabad.noisemeter"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.environment.noisemeter"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKey != null) {
            fun value(name: String) = requireNotNull(releaseKey.getProperty(name)) { "keystore.properties has no $name" }
            create("release") {
                storeFile = rootProject.file(value("storeFile"))
                storePassword = value("storePassword")
                keyAlias = value("keyAlias")
                keyPassword = value("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Licences of every dependency, generated from the real dependency graph into a resource, so the
// Licences page works offline. config/ adds the bundled IBM Plex fonts, which are not a dependency.
aboutLibraries {
    collect {
        configPath = file("config")
        fetchRemoteLicense = false
        fetchRemoteFunding = false
    }
    export {
        excludeFields.add("generated")
    }
}

/** Copies the repository's LICENSE into a raw resource, so the app shows the one real copy offline. */
abstract class CopyAppLicence : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licence: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = outputDir.file("raw/app_licence.txt").get().asFile
        target.parentFile.mkdirs()
        licence.get().asFile.copyTo(target, overwrite = true)
    }
}

androidComponents {
    onVariants { variant ->
        val copy = tasks.register<CopyAppLicence>("copy${variant.name.replaceFirstChar { it.uppercase() }}AppLicence") {
            licence = rootProject.layout.projectDirectory.file("LICENSE")
        }
        variant.sources.res?.addGeneratedSourceDirectory(copy, CopyAppLicence::outputDir)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.maplibre.android)
    implementation(libs.aboutlibraries.compose.m3)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}