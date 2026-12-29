plugins {
    alias(libs.plugins.android.application)
}

// Every GitHub Actions build gets a higher versionCode (run number), so a new
// APK installs over the old one and Android keeps the app data / login.
// Local builds fall back to a fixed value.
val ciRunNumber = System.getenv("MELLO_RUN_NUMBER")?.toIntOrNull() ?: 0
val ciBuildId = System.getenv("MELLO_BUILD_ID")?.toLongOrNull() ?: 0L

android {
    namespace = "com.baatchheet.codegenerator"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.baatchheet.codegenerator"
        minSdk = 27
        targetSdk = 36
        versionCode = 1000 + ciRunNumber
        versionName = "1.0.$ciRunNumber"
        buildConfigField("long", "BUILD_ID", "${ciBuildId}L")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
