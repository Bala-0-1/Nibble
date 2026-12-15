rootProject.name = "Nibble"

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Google-hosted Maven Central mirror FIRST: on this network, Cloudflare in front
        // of repo.maven.apache.org intermittently rate-limits/bot-blocks JVM clients
        // (bogus 404s with a __cf_bm cookie), which poisons Gradle's cache with
        // missing-artifact markers and variant-less descriptors. The GCS mirror serves
        // full metadata (.module included) and isn't behind Cloudflare.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Mirror first — see the note in pluginManagement.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

include(":composeApp")
