plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "cn.xzh.thermalassistant.data.local"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":content-model"))
    implementation(project(":diagnostic-engine"))
}

