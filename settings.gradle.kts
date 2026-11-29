// Tencent cloud mirrors are tried first so that dependency resolution stays
// fast on laboratory and home networks; the official repositories remain as
// fallbacks so the build is still reproducible anywhere.
pluginManagement {
    repositories {
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        mavenCentral()
    }
}

rootProject.name = "expense-tracker"
