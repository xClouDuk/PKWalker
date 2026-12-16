import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.pkwalker.mobile"
    compileSdk = 35

    defaultConfig {
        // Must match :wear applicationId for Wear OS DataClient / MessageClient sync.
        applicationId = "com.pkwalker.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 19
        versionName = "1.5.1"
    }

    val keystorePropsFile = rootProject.file("keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) {
            FileInputStream(keystorePropsFile).use { load(it) }
        }
    }
    val hasReleaseKeystore = keystorePropsFile.exists() &&
        keystoreProps.getProperty("storeFile") != null &&
        rootProject.file(keystoreProps.getProperty("storeFile")).exists()

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
    }

    androidResources {
        noCompress += "apk"
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*"
            )
        }
    }

    val bundledWatchAssetsDir = layout.buildDirectory.dir("generated/bundledWatchAssets")
    sourceSets.getByName("release").assets.srcDir(bundledWatchAssetsDir)
}

val bundleReleaseWatchApks by tasks.registering(Copy::class) {
    dependsOn(":wear:assembleRelease", ":watchface:assembleRelease")
    into(layout.buildDirectory.dir("generated/bundledWatchAssets/bundled_watch"))
    from(project(":wear").layout.buildDirectory.file("outputs/apk/release/wear-release.apk")) {
        rename { "pkwalker-watch-app.apk" }
    }
    from(project(":watchface").layout.buildDirectory.file("outputs/apk/release/watchface-release.apk")) {
        rename { "pkwalker-watch-face.apk" }
    }
}

tasks.matching {
    it.name in setOf(
        "generateReleaseAssets",
        "mergeReleaseAssets",
        "generateReleaseLintVitalReportModel",
        "lintVitalAnalyzeRelease",
        "lintAnalyzeRelease"
    )
}.configureEach {
    dependsOn(bundleReleaseWatchApks)
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    implementation(libs.play.services.wearable)
    implementation(libs.androidx.health.connect.client)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.okhttp)
    implementation(libs.commons.net)
    implementation(libs.libadb.android)
    implementation(libs.conscrypt.android)
    implementation(libs.bcpkix.jdk18on)
}
