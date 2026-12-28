import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val firebaseKey: String = run {
    val file = rootDir.resolve("../android/app/google-services.json")
    val root = JsonSlurper().parse(file) as Map<*, *>
    val client = (root["client"] as List<*>).first() as Map<*, *>
    val key = (client["api_key"] as List<*>).first() as Map<*, *>
    key["current_key"] as String
}

android {
    namespace = "com.vibenou.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vibenou.vibenou"
        minSdk = 26
        targetSdk = 36
        versionCode = 100
        versionName = "2.0.0-preview1"
        buildConfigField("String", "FIREBASE_KEY", "\"$firebaseKey\"")
        buildConfigField("String", "LAB", "\"\"")
    }

    signingConfigs {
        create("preview") {
            storeFile = file("preview.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".preview"
            signingConfig = signingConfigs.getByName("preview")
        }
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("preview")
        }
        create("lab") {
            initWith(getByName("preview"))
            applicationIdSuffix = ".lab"
            buildConfigField("String", "LAB", "\"10.0.2.2\"")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    packaging {
        resources.excludes += setOf("META-INF/*.version", "META-INF/versions/**", "DebugProbesKt.bin", "kotlin/**")
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.ktor.client.okhttp)
}
