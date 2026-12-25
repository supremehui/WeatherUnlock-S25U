plugins {
    id("com.android.application")
}

android {
    namespace = "com.weatherunlock"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.weatherunlock"
        minSdk = 26
        targetSdk = 35
        versionCode = 22
        versionName = "2.2-S25U-2D"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    // Compile-only stubs for the classic Xposed API. LSPosed provides the
    // real classes at runtime; compileOnly keeps the stubs out of the APK.
    compileOnly(files("libs/api-stubs.jar"))
}
