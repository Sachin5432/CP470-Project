plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.laurierpathway"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.laurierpathway"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Settings for the unit tests (./gradlew test). These only keep the test output clean.
    testOptions {
        unitTests.all {
            it.jvmArgs(
                // Mockito loads a helper into Java while the tests run. This allows it
                // without Java printing a warning about it.
                "-XX:+EnableDynamicAgentLoading",
                // Stops the "Sharing is only supported for boot loader classes" warning.
                "-Xshare:off",
                // Some tests give the seeder bad data on purpose, which makes it log
                // warnings. This file hides those warnings and only shows real errors.
                "-Djava.util.logging.config.file=" + file("src/test/resources/logging.properties")
            )
        }
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.recyclerview)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.room.testing)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}