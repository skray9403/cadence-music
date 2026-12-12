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
    }
}

rootProject.name = "Cadence"

includeBuild(settingsDir.resolve("third_party/MusicKit.android")) {
    dependencySubstitution {
        substitute(module("com.druware:musickit")).using(project(":musickit"))
    }
}
include(":app")
include(":macrobenchmark")
