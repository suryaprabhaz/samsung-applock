plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}
android {
    namespace = "com.rizz.rock"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.rizz.rock"
        minSdk = 29
        targetSdk = 37
        versionCode = 10
        versionName = "1.4.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}
dependencies {
    implementation(platform(libs.bom))
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.lifecycle)
    implementation(libs.biometric)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20250517")
    androidTestImplementation(libs.zxing)
    androidTestImplementation(libs.ext)
    androidTestImplementation(libs.runner)
}
