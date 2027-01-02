plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "uz.irregular.verbs"
    compileSdk = 34

    defaultConfig {
        applicationId = "uz.irregular.verbs"
        minSdk = 24
        targetSdk = 34
        versionCode = 23
        versionName = "2.12"
    }

    // Doimiy kalit: yangi versiya eskisining ustidan o'rnatiladi, natijalar o'chmaydi
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
