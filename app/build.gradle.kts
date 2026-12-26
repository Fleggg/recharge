import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// Clé de signature : sans ce fichier, la version release n'est pas signée.
val signature = Properties().apply {
    val fichier = rootProject.file("signature/signature.properties")
    if (fichier.exists()) fichier.inputStream().use { load(it) }
}

android {
    namespace = "be.recharge.e2008"
    compileSdk = 36

    defaultConfig {
        applicationId = "be.recharge.e2008"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "3.7"
    }

    signingConfigs {
        if (signature.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file("signature/" + signature.getProperty("fichier"))
                storePassword = signature.getProperty("motDePasse")
                keyAlias = signature.getProperty("alias")
                keyPassword = signature.getProperty("motDePasse")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true // le numéro de version, comparé à celui publié sur GitHub
    }
    androidResources { localeFilters += "fr" }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation(platform("androidx.compose:compose-bom:2025.11.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.52.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.52.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
