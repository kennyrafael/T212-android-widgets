plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.portfoliochart"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.portfoliochart"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    // One fixed key, so builds from GitHub and Android Studio update each other
    // and the saved history survives. Keep the repository private.
    signingConfigs {
        getByName("debug") {
            storeFile = file("personal.keystore")
            storePassword = "personal"
            keyAlias = "personal"
            keyPassword = "personal"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// The app itself uses only the Android framework: no third-party code sees the key.
dependencies {
    testImplementation("junit:junit:4.13.2")
}
