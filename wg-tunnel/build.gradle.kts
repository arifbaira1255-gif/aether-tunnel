plugins {
    id("com.android.library")
}

android {
    namespace = "com.wireguard.android.tunnel"
    compileSdk = 34
    ndkVersion = "26.1.10909125"

    defaultConfig {
        minSdk = 24
    }

    externalNativeBuild {
        cmake {
            path("tools/CMakeLists.txt")
        }
    }

    buildTypes {
        all {
            externalNativeBuild {
                cmake {
                    targets("libwg-go.so")
                    arguments("-DGRADLE_USER_HOME=${project.gradle.gradleUserHomeDir}")
                    // 16 KB page sizes: Android 15+ refuses to load a native library whose
                    // LOAD segments are not 16 KB aligned.
                    arguments("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
                }
            }
        }
        release {
            externalNativeBuild {
                cmake { arguments("-DANDROID_PACKAGE_NAME=com.aether.vpn") }
            }
        }
        debug {
            externalNativeBuild {
                cmake { arguments("-DANDROID_PACKAGE_NAME=com.aether.vpn.debug") }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        disable += "LongLogTag"
        disable += "NewApi"
    }
}

dependencies {
    implementation("androidx.annotation:annotation:1.8.0")
    implementation("androidx.collection:collection:1.4.2")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
}
