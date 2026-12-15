import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing: the key lives outside the repository. The path of its properties file comes from the
// environment variable ETMAL_SIGNING, default <home>/.etmal-signing/keystore.properties
// (keys: storeFile, storePassword, keyAlias, keyPassword). Without it, the release build stays unsigned.
val signingFile = file(System.getenv("ETMAL_SIGNING") ?: "${System.getProperty("user.home")}/.etmal-signing/keystore.properties")
val signingProps = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use { load(it) } }

android {
    namespace = "io.github.betuloo.etmal"
    compileSdk = 34
    defaultConfig {
        applicationId = "io.github.betuloo.etmal"
        minSdk = 26
        targetSdk = 34
        // Increase both for every release; the name also appears in the About dialog (AppInfo.VERSION)
        versionCode = 1
        versionName = "1.0.0"
    }
    signingConfigs {
        if (signingFile.exists()) {
            create("release") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    // Tells Android 13+ which languages the app has, so users can pick one per app in the system settings.
    // The default language of res/values is set in src/main/res/resources.properties.
    androidResources { generateLocaleConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests {
            // Robolectric: Android classes and real drawing in unit tests
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                // Gallery images of the render tests: app/build/renders/
                it.systemProperty("render.out", layout.buildDirectory.dir("renders").get().asFile.absolutePath)
            }
        }
    }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}
