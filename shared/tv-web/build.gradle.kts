import groovy.json.JsonSlurper
import java.awt.Image
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec

// The Samsung Tizen and LG webOS apps (Beta): one Kotlin/JS web app on the browser's DOM, with no
// UI framework and no npm package. The logic that needs no TV is in commonMain and is tested on
// the JVM; the two TV folders hold only their manifests (KS-Suite specs/plan-tizen-webos.md).
//
//   ./gradlew :shared:tv-web:jvmTest :shared:tv-web:check
//   ./gradlew :shared:tv-web:tvPackages [-PksVariant=dev] [-PversionName=X.Y.Z]
//
// tvPackages writes build/tv/tizen and build/tv/webos (what `tizen package` and `ares-package`
// take) and an unsigned .wgt. Signing and the .ipk need each maker's tools.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

// Logic written once in :shared and :shared:playback, compiled again here (their modules have no
// web target). Copied at build time, never edited here.
val reused = tasks.register<Sync>("reusedSources") {
    from(rootProject.file("shared/src/commonMain/kotlin")) {
        include(
            "com/ks/jaiplayer/player/NaturalOrder.kt",
            "com/ks/jaiplayer/player/SpeedSteps.kt",
            "com/ks/jaiplayer/player/TimeFormat.kt",
            "com/ks/jaiplayer/plugins/resume/ResumePositions.kt",
            "com/ks/jaiplayer/settings/SettingsStore.kt",
        )
    }
    from(rootProject.file("shared/playback/src/commonMain/kotlin")) {
        include("com/ks/jaiplayer/player/PlaybackSpeed.kt")
    }
    into(layout.buildDirectory.dir("generated/reused"))
}

/** The language files (ks-utility's shared ones, the app's, the TV web app's) as Kotlin maps. */
abstract class TvStrings : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val dirs: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val out: DirectoryProperty

    @TaskAction
    fun write() {
        fun escape(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("$", "\\$")
        val code = StringBuilder("package com.ks.jaiplayer.tvweb\n\n")
        for (language in listOf("en", "hi")) {
            val all = sortedMapOf<String, String>()
            dirs.files.forEach { dir ->
                val json = JsonSlurper().parseText(dir.resolve("$language.json").readText()) as Map<*, *>
                json.forEach { (key, value) ->
                    if (value is Map<*, *>) value.forEach { (form, text) -> all["$key#$form"] = text as String }
                    else all[key as String] = value as String
                }
            }
            code.append("internal val strings_$language: Map<String, String> = mapOf(\n")
            all.forEach { (k, v) -> code.append("    \"${escape(k)}\" to \"${escape(v)}\",\n") }
            code.append(")\n\n")
        }
        out.get().asFile.resolve("Strings.kt").apply { parentFile.mkdirs() }.writeText(code.toString())
    }
}

val languageDirs = files(
    rootProject.file("ks-utility/lang/common"),
    rootProject.file("shared/src/commonMain/lang"),
    file("lang"),
)
val strings = tasks.register<TvStrings>("tvStrings") {
    dirs.from(languageDirs)
    out.set(layout.buildDirectory.dir("generated/strings"))
}

val checkLanguageFiles = tasks.register<Exec>("checkLanguageFiles") {
    description = "Checks the TV web app's language files with the KS-Suite language-file check."
    inputs.files(languageDirs)
    commandLine(
        "node", rootProject.file("ks-utility/typescript/tools/lang.mjs").path, "check",
        rootProject.file("shared/src/commonMain/lang").path, file("lang").path,
    )
}

kotlin {
    jvmToolchain(17)
    jvm()
    // nodejs(), not browser(): the compiler's own single file is the app, so no webpack, no npm.
    js {
        outputModuleName.set("jaiplayer-tv")
        nodejs { testTask { enabled = false } }
        binaries.executable()
        // The oldest TVs targeted (2020) run Chromium 68 and 69.
        compilerOptions {
            target.set("es5")
            moduleKind.set(org.jetbrains.kotlin.gradle.dsl.JsModuleKind.MODULE_UMD)
        }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(reused)
            kotlin.srcDir(strings)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

tasks.named("check") { dependsOn(checkLanguageFiles) }

// The Node already installed for the language tools: nothing is downloaded (the build's
// repositories allow no distribution downloads).
listOf(rootProject, project).forEach { p ->
    p.plugins.withType<NodeJsPlugin> { p.the<NodeJsEnvSpec>().download.set(false) }
    p.plugins.withType<YarnPlugin> { p.the<YarnRootEnvSpec>().download.set(false) }
}
// There is no npm package to install: the app and its tests use none.
val npmTasks = setOf("kotlinNpmInstall", "kotlinStoreYarnLock", "kotlinRestoreYarnLock")
rootProject.tasks.matching { it.name in npmTasks }.configureEach { enabled = false }

// ---- TV packages ---------------------------------------------------------------------------------

val dev = providers.gradleProperty("ksVariant").orNull == "dev"
val tvVersion = providers.gradleProperty("versionName").orElse("0.0.0")

/** The app's own icon at the sizes the TVs ask for. */
abstract class TvIcons : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val out: DirectoryProperty

    @TaskAction
    fun draw() {
        val image = ImageIO.read(source.get().asFile)
        listOf("tizen/icon.png" to 512, "webos/icon.png" to 80, "webos/largeIcon.png" to 130).forEach { (name, size) ->
            val scaled = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            scaled.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                drawImage(image.getScaledInstance(size, size, Image.SCALE_SMOOTH), 0, 0, null)
                dispose()
            }
            ImageIO.write(scaled, "png", out.get().asFile.resolve(name).apply { parentFile.mkdirs() })
        }
    }
}

val icons = tasks.register<TvIcons>("tvIcons") {
    source.set(rootProject.file("shared/src/desktopMain/resources/jaiplayer-icon.png"))
    out.set(layout.buildDirectory.dir("generated/icons"))
}

val link = tasks.named<KotlinJsIrLink>("compileProductionExecutableKotlinJs")

fun tvContents(taskName: String, platform: String, folder: String, manifest: String, scripts: String) =
    tasks.register<Sync>(taskName) {
        val name = if (dev) "KS JaiPlayer DEV" else "KS JaiPlayer"
        val suffix = if (dev) ".dev" else ""
        // Tizen: a package ID is 10 letters and digits, so the DEV one is its own ID.
        val tizenPackage = if (dev) "KsJaiDev00" else "KsJaiPlyr0"
        val values = mapOf(
            "@NAME@" to name, "@VERSION@" to tvVersion.get(), "@SUFFIX@" to suffix, "@PACKAGE@" to tizenPackage,
        )
        inputs.properties(values)
        from(link.flatMap { it.destinationDirectory }) { include("*.js"); exclude("*.meta.js") }
        from("web") {
            filesMatching("index.html") { filter { it.replace("<!--platform-->", scripts) } }
        }
        from(rootProject.file("tv/$folder/$manifest")) {
            filter { line -> values.entries.fold(line) { text, (k, v) -> text.replace(k, v) } }
        }
        from(icons.map { it.out.get().dir(platform) })
        filteringCharset = "UTF-8"
        into(layout.buildDirectory.dir("tv/$platform"))
    }

val tizenContents = tvContents(
    "tizenContents", "tizen", "samsung-tizen", "config.xml",
    "<script src=\"\$WEBAPIS/webapis/webapis.js\"></script>",
)
val webosContents = tvContents("webosContents", "webos", "lg-webos", "appinfo.json", "")

val unsignedWgt = tasks.register<Zip>("unsignedWgt") {
    description = "The Tizen app zipped; a TV installs it only after `tizen package` signs it."
    from(tizenContents)
    archiveFileName.set("ks-jaiplayer-${tvVersion.get()}-tizen${if (dev) "-dev" else ""}-unsigned.wgt")
    destinationDirectory.set(layout.buildDirectory.dir("tv"))
}

// The steps a user follows to install each file, published beside it.
val installGuides = tasks.register<Sync>("installGuides") {
    listOf("samsung-tizen" to "tizen", "lg-webos" to "webos").forEach { (folder, name) ->
        from(rootProject.file("tv/$folder/INSTALL.md")) { rename { "INSTALL-$name.md" } }
    }
    into(layout.buildDirectory.dir("tv/guides"))
}

tasks.register("tvPackages") { dependsOn(unsignedWgt, webosContents, installGuides) }
