pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SubwayBell"

include(
    ":app",
    ":core:common",
    ":core:domain",
    ":core:data",
    ":core:location",
    ":core:alerts",
    ":core:ui",
    ":feature:home",
    ":feature:editor",
    ":feature:settings",
    ":feature:session",
)
