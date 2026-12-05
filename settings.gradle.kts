pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        // Fallback mirror for Maven Central when the primary endpoint omits or throttles older test artifacts.
        maven {
            name = "mavenCentralAsiaMirror"
            url = uri("https://maven-central-asia.storage-download.googleapis.com/maven2/")
            content {
                includeGroup("org.jetbrains.kotlinx")
                includeGroup("com.squareup")
                includeGroup("org.hamcrest")
                includeGroup("com.google.code.findbugs")
            }
        }
    }
}
rootProject.name = "Pary"
include(":app")
