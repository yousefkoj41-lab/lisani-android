plugins {
    id("com.android.application")
}

android {
    namespace = "com.englishjourney.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.englishjourney.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "2.11"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}
