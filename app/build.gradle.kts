import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.jhw.noorquran"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.nooreislam.quran"

        minSdk = 24
        targetSdk = 37

        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // The language is chosen in the app: every phone gets all eleven, not only its own from the Play Store.
    bundle {
        language {
            enableSplit = false
        }
    }

    // Unit tests run network code that logs; android.util.Log returns defaults there.
    // Robolectric (Room, SharedPref, Koin, assets) needs the merged resources and manifest.
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }

    // MigrationTestHelper reads the exported schemas as assets. Robolectric loads the debug variant's
    // merged assets, so they go into the debug assets only, never into release.
    sourceSets.getByName("debug").assets.directories.add("$projectDir/schemas")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (prayer times, HijrahDate) on API 24-25 too.
        isCoreLibraryDesugaringEnabled = true
    }

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
}

// Room writes each database version's schema here, so a migration can be checked against it.
room {
    schemaDirectory("$projectDir/schemas")
}

base {
    archivesName.set("Noor_Quran_VC_${android.defaultConfig.versionCode}_(${android.defaultConfig.versionName})")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Ktor: data/remote/NetworkClient
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    // Room: data/local. WorkManager: downloads and the prayer refresh (data/worker).
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)

    // Media3: PlayerService
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    // The phone's position, for prayer times and Qibla
    implementation(libs.play.services.location)


    // Scalable sizes (sdp) and scalable text sizes (ssp)
    implementation(libs.intuit.sdp)
    implementation(libs.intuit.ssp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
