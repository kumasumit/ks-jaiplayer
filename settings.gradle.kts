pluginManagement {
    repositories {
        google()
        mavenCentral()
        // Google's copy of Maven Central, used when Central refuses a CI runner (rate limits).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Google's copy of Maven Central, used when Central refuses a CI runner (rate limits).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
    }
}

rootProject.name = "ks-jaiplayer"

// The playback module and its FFmpeg decoder: all that another app gets when it includes this
// build for them (includeBuild, specs/playback-module.md).
include(":shared:playback")
include(":shared:ffmpeg")

if (gradle.parent == null) {
    // Generic KS-Suite helpers, from the pinned submodule (com.ks:utility).
    includeBuild("ks-utility/kotlin")

    include(":shared")
    // The Samsung Tizen and LG webOS apps (Kotlin/JS).
    include(":shared:tv-web")
    include(":desktop:mac", ":desktop:windows")
    // A sample third-party plugin for the desktop apps; never part of an installer.
    include(":desktop:plugin-sample")
    include(":mobile:android", ":tv:google-tv")
}
