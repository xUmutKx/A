plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.xumutkx.a"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.xumutkx.a"
        minSdk = 26
        targetSdk = 35
        ndk { abiFilters += "arm64-v8a" }
        val build = System.getenv("A_BUILD") ?: System.getenv("GITHUB_RUN_NUMBER")
        versionCode = (build ?: "1").toInt()
        versionName = "1.0." + (build ?: "0")
    }
    signingConfigs {
        create("rel") {
            storeFile = file("a.jks")
            storePassword = "a-release"
            keyAlias = "a"
            keyPassword = "a-release"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("rel")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17"; freeCompilerArgs += listOf("-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi", "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api") }
    buildFeatures { compose = true; buildConfig = false }
    packaging { jniLibs { useLegacyPackaging = true }; resources { excludes += setOf("/META-INF/**", "kotlin/**", "DebugProbesKt.bin") } }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
}

dependencies {
    implementation("org.luckypray:dexkit:2.3.0")
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-extended")
    compileOnly("de.robv.android.xposed:api:82")
}
