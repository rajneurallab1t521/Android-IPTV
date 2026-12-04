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

rootProject.name = "AndroidIptvPlayer"

include(":app")
include(":core:common")
include(":core:designsystem")
include(":core:network")
include(":core:security")
include(":core:database")
include(":core:preferences")
include(":domain:model")
include(":domain:repository")
include(":data:m3u")
include(":data:xtream")
include(":data:downloads")
include(":playback:media3")
include(":feature:playlist")
include(":feature:catalogue")
include(":feature:downloads")
include(":feature:settings")
