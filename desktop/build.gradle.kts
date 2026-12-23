import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * Sticker Lab for Windows (Compose for Desktop, JVM).
 *
 * It compiles the very same sources as the Android app (app/src/main/java and core/src/main/java): one code base, the same
 * project / prefab / archive formats. What Android offers and the desktop has not lives in
 * src/main/kotlin:
 *  - android/…, androidx/…: a small compatibility layer (android.graphics on Skia, Context,
 *    Uri, SharedPreferences, activity result launchers as file dialogs, …),
 *  - com/subspace/stickerlab/…: desktop versions of the few Android-only files listed in
 *    [androidOnly] (named *Desktop.kt, so the exclusions below never hit them).
 */
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

/** Shared files that only make sense on Android; replaced in src/main/kotlin. */
val androidOnly = listOf(
    "com/subspace/stickerlab/MainActivity.kt",
    "com/subspace/stickerlab/anim/GpuFx.kt",
    "com/subspace/stickerlab/anim/GpuEffects.kt",
    "com/subspace/stickerlab/anim/NodeGpu.kt",
    "com/subspace/stickerlab/anim/MeshMap.kt",
    "com/subspace/stickerlab/anim/OnePass.kt",
    "com/subspace/stickerlab/anim/VideoExport.kt",
    "com/subspace/stickerlab/ui/home/AnimatedThumb.kt",
)

sourceSets.main {
    kotlin.srcDir("../app/src/main/java")
    // the effects, renderer and data model (the Android app's :core module)
    kotlin.srcDir("../core/src/main/java")
    kotlin.exclude(androidOnly)
    if (project.hasProperty("noUi")) kotlin.exclude("com/subspace/stickerlab/ui/**")
    // Android resources the shared code loads (vector drawables)
    resources.srcDir("../app/src/main/res")
    resources.include("drawable/**")
}

// the Android unit tests run here too (against the desktop graphics; see src/test: a Robolectric stand-in)
sourceSets.test {
    kotlin.srcDir("../app/src/test/java")
}

tasks.test {
    maxHeapSize = "4g"
    // render checks write their pictures to desktop/build/render-check
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // the shared code opts in the Android way (per file); same on the desktop
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-Xexpect-actual-classes",
        )
    }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.components.resources)
    implementation(libs.kmp.lifecycle.viewmodel.compose)
    implementation(libs.kmp.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.swing)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.subspace.stickerlab.desktop.MainKt"
        jvmArgs += listOf("-Xmx4g")
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Sticker Lab"
            packageVersion = "0.4.0"
            description = "Turns stickers into animated GIFs"
            vendor = "SUBSPACE"
            windows {
                menuGroup = "Sticker Lab"
                shortcut = true
                dirChooser = true
                // fixed, so updates replace the installed version
                upgradeUuid = "6f4d7f3e-6a0b-4c1e-9a55-2f1d3b7c5e10"
            }
        }
    }
}

// ./gradlew :desktop:run -PappHome=<data folder> -PappArgs=<file to open>  (try things without touching %APPDATA%\StickerLab)
afterEvaluate {
    tasks.withType<JavaExec>().configureEach {
        if (name == "run") {
            project.findProperty("appHome")?.let { systemProperty("stickerlab.home", it.toString()) }
            project.findProperty("appArgs")?.let { args(it.toString()) }
        }
    }
}
