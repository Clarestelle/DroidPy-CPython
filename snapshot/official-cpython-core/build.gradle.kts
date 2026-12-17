plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":python-package-core"))
    implementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}
