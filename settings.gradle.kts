pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        // Google's mirror of Maven Central: the same artifacts, and more reliable from some networks.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central: the same artifacts, and more reliable from some networks.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "Tend"

include(":app")
include(":core:rules")
include(":core:design")
include(":core:data")
include(":core:ai")
include(":widget")
include(":baselineprofile")
