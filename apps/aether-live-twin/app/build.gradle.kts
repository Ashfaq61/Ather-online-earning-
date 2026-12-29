plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.aether.livetwin.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aether.livetwin"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
    }
}

dependencies {
    implementation(project(":live-twin-runtime"))
}
