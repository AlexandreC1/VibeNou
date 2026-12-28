import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val google = JsonSlurper().parse(rootDir.resolve("../android/app/google-services.json")) as Map<*, *>

val firebaseKey: String = run {
    val client = (google["client"] as List<*>).first() as Map<*, *>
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
        versionCode = 101
        versionName = "2.0.0-preview2"
        buildConfigField("String", "FIREBASE_KEY", "\"$firebaseKey\"")
        buildConfigField("String", "LAB", "\"\"")
        listOf("PUSH_APP", "PUSH_PROJECT", "PUSH_SENDER").forEach { buildConfigField("String", it, "\"\"") }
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
        release {
            val project = google["project_info"] as Map<*, *>
            val client = ((google["client"] as List<*>).first() as Map<*, *>)["client_info"] as Map<*, *>
            buildConfigField("String", "PUSH_APP", "\"${client["mobilesdk_app_id"]}\"")
            buildConfigField("String", "PUSH_PROJECT", "\"${project["project_id"]}\"")
            buildConfigField("String", "PUSH_SENDER", "\"${project["project_number"]}\"")
        }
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
            listOf("PUSH_APP", "PUSH_PROJECT", "PUSH_SENDER").forEach { buildConfigField("String", it, "\"\"") }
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
    implementation(libs.firebase.messaging)
    constraints { implementation(libs.androidx.fragment) }
}
