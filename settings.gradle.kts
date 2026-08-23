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

rootProject.name = "ThermalControlAssistant"

include(
    ":app",
    ":calculation-core",
    ":content-model",
    ":data-local",
    ":diagnostic-engine",
)

