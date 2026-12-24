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
    // GitHub Actions passes in a private signing key from the repository's secrets.
    // Without one, Android's usual debug key signs the build.
    val signingKey = System.getenv("KEYSTORE_FILE")
    if (signingKey != null) {
        signingConfigs.getByName("debug") {
            storeFile = file(signingKey)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "personal"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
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
