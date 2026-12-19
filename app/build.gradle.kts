plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.mikepenz.aboutlibraries.plugin")
}

android {
    namespace = "com.flxholle.quicktiles"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.asdoi.quicktiles.haoke"
        minSdk = 24
        targetSdk = 35
        versionCode = 21
        versionName = "1.8-haoke.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "HAOKE_SOFTWARE_ID", "\"eb39dc102faaad1c\"")
        buildConfigField("String", "HAOKE_SOURCE_URL", "\"https://github.com/zh1414319052-lgtm/quick-tiles-haoke\"")

        resourceConfigurations += listOf(
            "en",
            "zh", "zh-rCN", "zh-rSG", "zh-rTW", "zh-rHK", "zh-rMO",
            "b+zh+Hans", "b+zh+Hant"
        )
    }

    buildFeatures {
        buildConfig = true
        aidl = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            buildConfigField("String", "HAOKE_UPDATE_CHANNEL", "\"stable\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            buildConfigField("String", "HAOKE_UPDATE_CHANNEL", "\"qa\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {
    implementation(libs.aboutlibraries.core)
    implementation(libs.aboutlibraries.view)
    implementation(libs.searchpreference)

    implementation(libs.androidx.preference.ktx)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
