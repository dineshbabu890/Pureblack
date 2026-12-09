plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.dinesh.pureblack.overlay"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dinesh.pureblack.overlay"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Unsigned RROs are signed with debug/platform or test key in CI so Android can mount them
            signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
