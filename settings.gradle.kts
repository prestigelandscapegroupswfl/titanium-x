pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "Colossus"
include(":app")
include(":baselineprofile")
// The prebuilt decoder is the default; avoid provisioning an unused native toolchain.
val localBuildProperties = java.util.Properties().apply {
    file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val buildLocalFfmpeg = providers.gradleProperty("useLocalFfmpegDecoder").orNull
    ?: System.getenv("USE_LOCAL_FFMPEG_DECODER")
    ?: localBuildProperties.getProperty("USE_LOCAL_FFMPEG_DECODER", "false")
if (buildLocalFfmpeg.lowercase() in setOf("true", "1", "yes")) {
    include(":ffmpeg-decoder-downmix")
}
