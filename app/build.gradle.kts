import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Release signing comes from keystore.properties (gitignored) or, in CI, from environment
// variables filled from GitHub Secrets. Never commit the keystore (lld/03-architecture.md).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? = keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "app.slothandsteady"
    // Compose 1.13 / core 1.19 need API 37.1 at compile time; targetSdk stays 36 until 37's behaviour changes are reviewed.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.slothandsteady"
        minSdk = 26
        targetSdk = 36
        // CI's release job sets SAS_BUILD_NUMBER (the run number), so every published build is newer than the
        // last and Obtainium sees it as an update (D57). Local and test builds stay 1 / 0.1.0.
        val build = System.getenv("SAS_BUILD_NUMBER")?.toIntOrNull()
        versionCode = build ?: 1
        versionName = if (build != null) "0.1.$build" else "0.1.0"
    }

    signingConfigs {
        val storePath = signingValue("storeFile", "SAS_KEYSTORE_PATH")
        if (storePath != null) {
            create("release") {
                storeFile = file(storePath)
                storePassword = signingValue("storePassword", "SAS_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SAS_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SAS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Debug installs beside release (D45): tools/seed needs a debuggable build, release checks need the real one.
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric screenshot tests: one JVM, bounded heap (lld/10-tooling.md, memory budget).
        unitTests.all {
            it.maxHeapSize = "1536m"; it.maxParallelForks = 1
            // -Pfixtures.write=true regenerates app/src/test/resources/fixtures (lld/12-ui-testing.md, phase 6)
            it.systemProperty("fixtures.write", providers.gradleProperty("fixtures.write").getOrElse("false"))
        }
    }
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.glance.appwidget)
    implementation(libs.androidx.work.runtime)
    implementation(libs.health.connect)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.profileinstaller)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}

// Screenshot baselines are committed (lld/12-ui-testing.md, phase 7). Compare images and the report stay in build/.
roborazzi {
    outputDir.set(file("src/test/screenshots"))
}
