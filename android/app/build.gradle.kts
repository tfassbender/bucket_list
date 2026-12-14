import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// --- Version -----------------------------------------------------------------------------------
// The only place to change for a release. versionCode is derived from it and must grow with every
// update: MAJOR * 10000 + MINOR * 100 + PATCH (1.0.0 -> 10000).
val appVersion = "1.0.0"
val appVersionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must be < 100" }
    major * 10_000 + minor * 100 + patch
}

// --- Release signing -----------------------------------------------------------------------------
// The key lives in android/signing/ (gitignored, the repo is public). Every release must be signed with
// the same key, otherwise Android refuses the update. Without signing/ the release build is unsigned.
val releaseSigningFile = rootProject.file("signing/keystore.properties")
val releaseSigning = releaseSigningFile.takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use { load(it) } }
}

// Server of the release build (gradle.properties or -PreleaseApiBaseUrl=https://.../).
val releaseApiBaseUrl = providers.gradleProperty("releaseApiBaseUrl").getOrElse("").trim()

android {
    namespace = "com.tfassbender.bucketlist"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.tfassbender.bucketlist"
        minSdk = 31
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // A separate app next to the real one: own ID, own name, own storage.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "Bucket List (Debug)"
            // Local dev server (./gradlew :backend:quarkusDev in the repo root). 10.0.2.2 is the host machine
            // as seen from the emulator; on a real device use `adb reverse tcp:4724 tcp:4724` and
            // -PdevApiBaseUrl=http://localhost:4724/. Plain HTTP only works for these local hosts.
            val devApiBaseUrl = providers.gradleProperty("devApiBaseUrl").getOrElse("http://10.0.2.2:4724/")
            buildConfigField("String", "API_BASE_URL", "\"$devApiBaseUrl\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigning != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    bundle {
        // The language can be switched in the app (account setting), so every bundle contains all languages.
        language { enableSplit = false }
    }
    androidResources {
        // Per-app language (Android 13+ settings page), see res/xml/locales_config.xml.
        generateLocaleConfig = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        // Plain JVM unit tests may touch android.* classes (e.g. Log) without crashing.
        unitTests.isReturnDefaultValues = true
    }
}

// The release build needs a real server address (https).
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        require(releaseApiBaseUrl.startsWith("https://") && releaseApiBaseUrl.endsWith("/")) {
            "Set releaseApiBaseUrl (https://.../) in android/gradle.properties or with -PreleaseApiBaseUrl=..."
        }
    }
}

// Integration tests against another server: ./gradlew testDebugUnitTest -Dbucketlist.it.baseUrl=http://localhost:4724/
tasks.withType<Test>().configureEach {
    System.getProperty("bucketlist.it.baseUrl")?.let { systemProperty("bucketlist.it.baseUrl", it) }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.tink.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
