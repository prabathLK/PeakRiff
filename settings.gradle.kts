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
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven("https://jitpack.io")
    }
}

rootProject.name = "PeakRiff"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

val desktopOnly = providers.gradleProperty("peakriff.desktopOnly")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(false)

include(
    ":core:model",
    ":core:stream",
    ":desktop",
)

if (!desktopOnly) {
    include(
        ":app",
        ":core:common",
        ":core:database",
        ":core:datastore",
        ":core:data",
        ":core:player",
        ":core:designsystem",
        ":core:ui",
        ":feature:home",
        ":feature:explore",
        ":feature:library",
        ":feature:settings",
    )
}
