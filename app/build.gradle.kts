plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.asnproject.asnpdf"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.asnproject.asnpdf"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.4.1"
    }

    signingConfigs {
        // Penandatanganan rilis opsional: isi via gradle.properties/lingkungan; tanpa itu APK rilis tidak bertanda tangan.
        val keystore = providers.gradleProperty("asnKeystore").orElse(providers.environmentVariable("ASN_KEYSTORE")).orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.gradleProperty("asnKeystorePassword").orElse(providers.environmentVariable("ASN_KEYSTORE_PASSWORD")).orNull
                keyAlias = providers.gradleProperty("asnKeyAlias").orElse(providers.environmentVariable("ASN_KEY_ALIAS")).orNull
                keyPassword = providers.gradleProperty("asnKeyPassword").orElse(providers.environmentVariable("ASN_KEY_PASSWORD")).orNull
            }
        }
    }

    androidResources {
        localeFilters += "id"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.3"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE*"
            excludes += "META-INF/NOTICE*"
            excludes += "META-INF/*.SF"
            excludes += "META-INF/*.DSA"
            excludes += "META-INF/*.RSA"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-ripple")
    implementation("androidx.navigation:navigation-compose:2.7.5")

    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.11.1")
    testImplementation("androidx.test:core-ktx:1.5.0")
}
