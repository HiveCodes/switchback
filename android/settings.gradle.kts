pluginManagement {
    repositories {
        google()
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

rootProject.name = "switchback"

include(":app")
include(":core:model", ":core:designsystem", ":core:data", ":core:map")
include(
    ":feature:discover",
    ":feature:trail",
    ":feature:map",
    ":feature:record",
    ":feature:saved",
    ":feature:onboarding",
    ":feature:settings",
)
