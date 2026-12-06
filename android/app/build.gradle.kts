import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.thomasguillot.whitenoise"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.thomasguillot.whitenoise"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

}

val loopKeys = listOf("brown", "pink", "white", "fan")

abstract class CopyLoops : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val loops: ConfigurableFileCollection

    @get:Input
    abstract val keys: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val files = loops.files.associateBy { it.nameWithoutExtension }
        val missing = keys.get().filter { it !in files }
        check(missing.isEmpty()) { "Missing loop files in audio/loops: $missing" }
        val raw = outputDir.get().asFile.resolve("raw")
        raw.deleteRecursively()
        raw.mkdirs()
        keys.get().forEach { files.getValue(it).copyTo(raw.resolve("$it.m4a")) }
        val keep = keys.get().joinToString(",") { "@raw/$it" }
        raw.resolve("keep.xml").writeText(
            """<?xml version="1.0" encoding="utf-8"?>
<resources xmlns:tools="http://schemas.android.com/tools" tools:keep="$keep" />
""",
        )
    }
}

val copyLoops = tasks.register<CopyLoops>("copyLoops") {
    loops.from(fileTree(rootProject.file("../audio/loops")) { include("*.m4a") })
    keys.set(loopKeys)
}

val verifyReleaseLoops = tasks.register("verifyReleaseLoops") {
    val apk = layout.buildDirectory.file("outputs/apk/release/app-release-unsigned.apk")
    inputs.file(apk)
    doLast {
        val entries = ZipFile(apk.get().asFile).use { zip ->
            zip.entries().asSequence().map { it.name }.toList()
        }
        val missing = loopKeys.filter { key -> entries.none { it == "res/raw/$key.m4a" } }
        check(missing.isEmpty()) { "Release APK is missing loops: $missing" }
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(verifyReleaseLoops) }

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(copyLoops, CopyLoops::outputDir)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
