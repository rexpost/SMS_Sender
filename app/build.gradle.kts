plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "ir.example.smsforwarder"
    compileSdk = 34
    defaultConfig {
        applicationId = "ir.example.smsforwarder"
        minSdk = 23
        targetSdk = 34
        val build = System.getenv("BUILD_NUMBER")?.toIntOrNull() ?: 0
        versionCode = 100 + build
        versionName = "2.$build"
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("release.jks")
            storePassword = "smssender"
            keyAlias = "smssender"
            keyPassword = "smssender"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("fixed") }
        getByName("release") { signingConfig = signingConfigs.getByName("fixed") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
