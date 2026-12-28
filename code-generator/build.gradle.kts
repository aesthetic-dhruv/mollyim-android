plugins {
  alias(libs.plugins.android.application)
}

android {
  namespace = "com.baatchheet.codegenerator"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.baatchheet.codegenerator"
    minSdk = 27
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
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

