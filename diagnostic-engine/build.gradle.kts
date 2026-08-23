plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":calculation-core"))
    implementation(project(":content-model"))
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

