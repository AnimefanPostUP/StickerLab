import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/*
 * FX Tester (Windows): renders only the effects dropped into anim/ext/, nothing else of the app.
 * Run:  ./gradlew :fxtester:run         (a dialog asks which anim/ext files to compile in; multi-select)
 *       ./gradlew :fxtester:run -PfxAll  (no dialog: all of them)
 * It compiles the app's anim/, data/ and gif/ sources (no ui/) on the desktop compatibility layer of
 * :desktop, always on the CPU path, plus the selected ext files and a generated ExtRegistry.
 */
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

val appSrc = "../app/src/main/java"
// the effects, renderer and data model are the :core module's sources
val coreSrc = "../core/src/main/java"
val extDir = file("$coreSrc/com/subspace/stickerlab/anim/ext")
val selFile = layout.buildDirectory.file("fxtester/selection.txt").get().asFile
val genDir = layout.buildDirectory.dir("generated/ext").get().asFile

sourceSets.main {
    kotlin.srcDir(appSrc)
    kotlin.srcDir(coreSrc)
    kotlin.exclude(
        "com/subspace/stickerlab/MainActivity.kt",
        "com/subspace/stickerlab/ui/**",
        "com/subspace/stickerlab/anim/ext/**", // replaced by the selected copies in genDir
        "com/subspace/stickerlab/anim/GpuFx.kt",
        "com/subspace/stickerlab/anim/GpuEffects.kt",
        "com/subspace/stickerlab/anim/NodeGpu.kt",
        "com/subspace/stickerlab/anim/VideoExport.kt",
    )
    // the Android compatibility layer of :desktop (no desktop UI)
    kotlin.srcDir("../desktop/src/main/kotlin")
    kotlin.exclude("androidx/lifecycle/**")
    kotlin.include("android/**", "androidx/**", "com/subspace/stickerlab/R.kt", "com/subspace/stickerlab/anim/*Desktop.kt")
    kotlin.srcDir(genDir)
    java.srcDir("../desktop/src/main/java")
    resources.srcDir("../app/src/main/res")
    resources.include("drawable/**")
}
// the include list above also filters the app sources: list them too
sourceSets.main { kotlin.include("com/subspace/stickerlab/anim/**", "com/subspace/stickerlab/data/**", "com/subspace/stickerlab/gif/**", "ext/**", "com/subspace/stickerlab/fxtester/**") }

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api", "-Xexpect-actual-classes")
    }
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.swing)
}

// 1. the dialog (multi-select of the ext files), 2. copy the chosen files + write the registry
val fxSelect = tasks.register<Exec>("fxSelect") {
    onlyIf { !project.hasProperty("fxAll") }
    outputs.upToDateWhen { false }
    doFirst { selFile.parentFile.mkdirs() }
    commandLine(File(System.getProperty("java.home"), "bin/java").path, file("FxSelect.java").path, extDir.path, selFile.path)
}

val genExt = tasks.register("genExt") {
    dependsOn(fxSelect)
    outputs.upToDateWhen { false }
    doLast {
        genDir.deleteRecursively(); File(genDir, "ext").mkdirs()
        val all = (extDir.listFiles { f -> f.extension == "kt" && f.name != "ExtRegistry.kt" } ?: emptyArray()).sortedBy { it.name }
        val chosen = if (project.hasProperty("fxAll") || !selFile.exists()) all
        else selFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.let { names -> all.filter { it.name in names } }
        val calls = ArrayList<String>()
        for (f in chosen) {
            f.copyTo(File(genDir, "ext/${f.name}"))
            Regex("""fun\s+GenReg\.(\w+)\(\)""").findAll(f.readText()).forEach { calls += it.groupValues[1] }
        }
        File(genDir, "ext/ExtRegistry.kt").writeText(
            "package com.subspace.stickerlab.anim\n\ninternal fun GenReg.extFx() {\n" + calls.joinToString("") { "    $it()\n" } + "}\n"
        )
        println("FX Tester: ${chosen.size} ext file(s): ${chosen.joinToString { it.name }}")
    }
}
tasks.withType<KotlinCompile>().configureEach { dependsOn(genExt) }

compose.desktop {
    application {
        mainClass = "com.subspace.stickerlab.fxtester.MainKt"
        jvmArgs += listOf("-Xmx2g")
    }
}

// ./gradlew :fxtester:run -PfxAll -PappArgs="--shot out.png"  (headless contact sheet of the selected effects)
afterEvaluate {
    tasks.withType<JavaExec>().configureEach { if (name == "run") project.findProperty("appArgs")?.let { args(it.toString().split(" ")) } }
}
