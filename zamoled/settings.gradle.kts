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
rootProject.name = "Zamoled"
include(":app")
// Start-up measuring, only with -Pprofile (see .github/workflows/zamoled-profile.yml).
if (providers.gradleProperty("profile").isPresent) include(":baselineprofile")
