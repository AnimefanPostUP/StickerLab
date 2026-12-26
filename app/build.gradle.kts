import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.subspace.stickerlab"
    compileSdk = 36
    // for the native render core (src/main/rust, built by cargoBuild below)
    ndkVersion = "26.1.10909125"

    defaultConfig {
        applicationId = "com.subspace.stickerlab"
        // same baseline as StickerCreator (Android 13+, targets Android 16)
        minSdk = 33
        targetSdk = 36
        versionCode = 16
        versionName = "0.16.0"
        // the commit it was built from ("+" = with changes since), for the Debug tab's report
        val build = runCatching {
            providers.exec { commandLine("git", "describe", "--always", "--dirty=+", "--exclude=*") }.standardOutput.asText.get().trim()
        }.getOrDefault("")
        resValue("string", "build_id", build.ifEmpty { "unknown" })
    }

    // release signing: from keystore.properties (git-ignored; the key itself lives outside the repo).
    // Without that file the release build stays unsigned.
    val keyProps = Properties().apply {
        rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    signingConfigs {
        if (keyProps.getProperty("storeFile") != null) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            resValue("string", "app_name", "Sticker Lab Debug")
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // as fast as a release (not debuggable), signed with the debug key: to install without the
        // release key, beside the debug and the release app
        create("preview") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            resValue("string", "app_name", "Sticker Lab Preview")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    // lint of release-like builds (preview too) takes most of a rebuild's time: only when asked for,
    // for an actual release (-PreleaseLint)
    lint {
        checkReleaseBuilds = providers.gradleProperty("releaseLint").isPresent
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// The native render core (Rust, src/main/rust): built with cargo-ndk for arm64 into
// build/rustJniLibs and packed as libstickerlab_native.so. Without it (other ABIs, unit tests)
// NativeCore reports itself unavailable and the Kotlin paths are used.
val rustDir = file("src/main/rust")
val rustOut = layout.buildDirectory.dir("rustJniLibs")
val cargoBuild by tasks.registering(Exec::class) {
    description = "Builds the native render core (Rust) for arm64-v8a with cargo-ndk"
    workingDir = rustDir
    inputs.dir(rustDir.resolve("src"))
    inputs.file(rustDir.resolve("Cargo.toml"))
    outputs.dir(rustOut)
    val home = System.getProperty("user.home")
    val cargo = listOf("$home/.cargo/bin/cargo.exe", "$home/.cargo/bin/cargo").firstOrNull { file(it).exists() } ?: "cargo"
    environment("ANDROID_NDK_HOME", android.ndkDirectory.absolutePath)
    environment("CARGO_TARGET_DIR", layout.buildDirectory.dir("rust").get().asFile.absolutePath)
    commandLine(cargo, "ndk", "-t", "arm64-v8a", "--platform", "33", "-o", rustOut.get().asFile.absolutePath, "build", "--release")
}
android.sourceSets["main"].jniLibs.srcDir(rustOut)
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach { dependsOn(cargoBuild) }

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    // the effects, the renderer and the data model: their own module, compiled (and dexed) only when they change
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
