import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.pkwalker.watchface"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pkwalker.watchface"
        minSdk = 34
        targetSdk = 35
        versionCode = 13
        versionName = "1.3.6"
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
}
