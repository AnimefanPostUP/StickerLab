import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * The core of Sticker Lab: the effects and their shaders, the renderer (anim/), the data model and
 * file formats (data/) and the GIF encoder (gif/). No UI. A module of its own so that a change to the
 * app's UI does not compile or dex any of this again, and a change in here only recompiles the UI's
 * files that use what changed (Kotlin compares the module's public API, not its bodies).
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.subspace.stickerlab.core"
    compileSdk = 36
    defaultConfig {
        minSdk = 33
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui.graphics)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
}
