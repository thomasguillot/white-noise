import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.BuiltArtifactsLoader
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.whitenoise.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.whitenoise.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    val keystorePath = System.getenv("WN_KEYSTORE_FILE")
    if (keystorePath != null) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("WN_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("WN_KEY_ALIAS")
                keyPassword = System.getenv("WN_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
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

val loopNames = listOf("white", "pink", "brown")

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
    keys.set(loopNames)
}

abstract class VerifyRelease : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkFolder: DirectoryProperty

    @get:Internal
    abstract val artifactsLoader: Property<BuiltArtifactsLoader>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val aapt2: RegularFileProperty

    @get:Input
    abstract val loopKeys: ListProperty<String>

    @get:Input
    abstract val forbiddenPermissions: ListProperty<String>

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun verify() {
        val apk = checkNotNull(artifactsLoader.get().load(apkFolder.get())) { "No built artifacts in ${apkFolder.get()}" }
            .elements.single().outputFile

        fun aapt2(vararg args: String): String {
            val out = ByteArrayOutputStream()
            execOperations.exec {
                commandLine(aapt2.get().asFile.absolutePath, *args, apk)
                standardOutput = out
            }
            return out.toString()
        }

        val resources = aapt2("dump", "resources")
        val missing = loopKeys.get().filter { key -> "raw/$key" !in resources.lineSequence().map { it.trim().substringAfterLast(' ') } }
        check(missing.isEmpty()) { "Release APK is missing loops: $missing" }

        val permissions = aapt2("dump", "permissions")
        val found = forbiddenPermissions.get().filter { it in permissions }
        check(found.isEmpty()) { "Release APK requests forbidden permissions: $found" }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(copyLoops, CopyLoops::outputDir)
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val verify = tasks.register<VerifyRelease>("verify${variant.name.replaceFirstChar { it.uppercase() }}Loops") {
            apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
            artifactsLoader.set(variant.artifacts.getBuiltArtifactsLoader())
            aapt2.set(sdkComponents.aapt2.flatMap { it.executable })
            loopKeys.set(loopNames)
            forbiddenPermissions.set(listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE"))
        }
        tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(verify) }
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
