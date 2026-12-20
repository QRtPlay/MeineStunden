import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "de.meinestunden.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "de.meinestunden.app"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0-beta.1"
        resourceConfigurations.addAll(listOf("en", "de"))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val propFile = file("../keystore.properties").takeIf { it.exists() }
                ?: file(System.getProperty("user.home") + "/MeineStunden-signing/keystore.properties").takeIf { it.exists() }
            if (propFile != null && propFile.exists()) {
                val props = Properties()
                FileInputStream(propFile).use { fis ->
                    props.load(fis)
                }
                val sf = props.getProperty("storeFile")
                if (sf != null) {
                    storeFile = if (file(sf).exists()) file(sf) else file(System.getProperty("user.home") + "/MeineStunden-signing/" + sf)
                }
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.compose.material:material-icons-core")
    // Room via KSP
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation("androidx.sqlite:sqlite:2.4.0")
    ksp(libs.androidx.room.compiler)
    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    // DocumentFile for SAF
    implementation("androidx.documentfile:documentfile:1.0.1")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
