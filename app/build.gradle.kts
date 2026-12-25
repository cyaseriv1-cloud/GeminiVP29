plugins {
    id("com.android.application")
}

android {
    namespace = "com.vp29.gemini"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vp29.gemini"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

dependencies {
    // Única dependencia mínima para FileProvider (fotos seguras con la cámara giratoria)
    implementation("androidx.core:core:1.13.1")
}
