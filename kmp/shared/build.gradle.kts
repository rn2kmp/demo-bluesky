plugins {
    kotlin("multiplatform") version "2.4.21"
    id("com.android.kotlin.multiplatform.library") version "9.1.1"
    id("org.jetbrains.compose") version "1.12.2"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("dev.rn2kmp") version "0.1.1"
}

group = "xyz.blueskyweb.app"
version = "1.0.0"

rn2kmp {
    packageDirectory = file("../../packages/react-native-bluesky-kmp")
    packageName = "react-native-bluesky-kmp"
}

kotlin {
    android {
        namespace = "xyz.blueskyweb.app.kmp"
        compileSdk = 37
        minSdk = 24
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets.androidMain.dependencies {
        implementation("androidx.media3:media3-exoplayer:1.9.1")
        implementation("androidx.media3:media3-exoplayer-hls:1.9.1")
        implementation("androidx.media3:media3-ui:1.9.1")
    }

    sourceSets.commonMain.dependencies {
        implementation("org.jetbrains.compose.runtime:runtime:1.12.2")
        implementation("org.jetbrains.compose.foundation:foundation:1.12.2")
        implementation("org.jetbrains.compose.ui:ui:1.12.2")
        implementation("io.coil-kt.coil3:coil-compose:3.6.3")
        implementation("io.coil-kt.coil3:coil-network-ktor3:3.6.3")
        implementation("io.ktor:ktor-client-engine-defaults:3.6.2")
    }
}
