import com.android.build.api.variant.BuildConfigField
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.baselineprofile)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    // Installs the Baseline Profile on a sideloaded APK; Play would do it for an app from the store.
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.faceentry.zenny"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.faceentry.zenny"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            // Override with -Pzenny.releaseBaseUrl=https://... (or in ~/.gradle/gradle.properties).
            val releaseBaseUrl = providers.gradleProperty("zenny.releaseBaseUrl")
                .orElse("https://api.zenny.example/").get()
            buildConfigField("String", "BASE_URL", "\"$releaseBaseUrl\"")
            buildConfigField("boolean", "SAMPLE_DATA", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        debug {
            buildConfigField("String", "BASE_URL", "\"http://10.0.2.2:8000/\"")
            // -Pzenny.sampleData=false talks to the local backend instead.
            buildConfigField("boolean", "SAMPLE_DATA", providers.gradleProperty("zenny.sampleData").getOrElse("true"))
        }

        // "Zenny Preview": sample data at release speed, installed next to the real app.
        create("preview") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".preview"
            buildConfigField("boolean", "SAMPLE_DATA", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // One profile, generated from release (:androidApp:generateReleaseBaselineProfile), shipped by Preview too.
    sourceSets.getByName("preview").baselineProfiles.srcDir("src/release/generated/baselineProfiles")
}

baselineProfile {
    saveInSrc = true
    automaticGenerationDuringBuild = false
}

// The plugin's profiling builds of release never ship. They answer from SampleServer so the journey can sign in
// without a backend; release itself keeps SAMPLE_DATA=false.
androidComponents {
    onVariants { variant ->
        if (variant.buildType in setOf("nonMinifiedRelease", "benchmarkRelease")) {
            variant.buildConfigFields?.put("SAMPLE_DATA", BuildConfigField("boolean", "true", "Baseline Profile journey"))
        }
    }
}