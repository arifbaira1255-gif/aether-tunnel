plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.aether.vpn"
    compileSdk = 34
    ndkVersion = "26.1.10909125"

    defaultConfig {
        applicationId = "com.aether.vpn"
        minSdk = 24
        targetSdk = 34
        versionCode = 11
        versionName = "1.7.0"
        vectorDrawables { useSupportLibrary = true }
    }

    val keystoreFile = file("../keystore/release.jks")
    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = keystoreFile
                storePassword = "aethertunnel"
                keyAlias = "aether"
                keyPassword = "aethertunnel"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")

    // Real userspace WireGuard tunnel, built from source with the WARP patch.
    //
    // The published AAR cannot talk to Cloudflare WARP: upstream wireguard-go always
    // sends zeroes in the 3 header bytes that follow the message type, while WARP reads
    // its 24-bit client id out of exactly those bytes and silently drops any packet
    // whose value does not match the registered device. That is why the tunnel used to
    // come up, show "connected", and carry no traffic. The :wg-tunnel module vendors a
    // patched wireguard-go that accepts a `reserved=` UAPI key and writes it into every
    // handshake and transport header.
    implementation(project(":wg-tunnel"))

    debugImplementation("androidx.compose.ui:ui-tooling")
}
