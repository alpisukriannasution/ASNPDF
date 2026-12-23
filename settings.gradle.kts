// Catatan: repo mirror Maven Central milik Google dipakai untuk menghindari
// HTTP 429 (Too Many Requests) dari repo.maven.apache.org pada IP bersama GitHub Actions.
// pluginManagement harus menjadi pernyataan pertama di file ini.
pluginManagement {
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}

rootProject.name = "ASN PDF"
include(":app")
