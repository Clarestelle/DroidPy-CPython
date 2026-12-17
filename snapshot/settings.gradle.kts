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
        maven("https://jitpack.io")
    }
}

rootProject.name = "DroidPy"
include(":app", ":terminal-view", ":python-package-core", ":official-cpython-core", ":official-cpython-android")

project(":python-package-core").projectDir = file("../python-package-core")
project(":official-cpython-core").projectDir = file("../official-cpython-core")
project(":official-cpython-android").projectDir = file("../official-cpython-android")
