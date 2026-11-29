pluginManagement {
    repositories {
        // Google's mirror of Maven Central: the same artifacts, and more reliable from some networks.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        // Google's mirror of Maven Central: the same artifacts, and more reliable from some networks.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
rootProject.name = "build-logic"
