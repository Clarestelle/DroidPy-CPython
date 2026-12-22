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

rootProject.name = "DroidPy-CPython"
include(
    ":python-package-core",
    ":python-package-sharing-core",
    ":official-cpython-core",
    ":official-cpython-android"
)
