import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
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

        // Firebase Analytics and Crashlytics: release builds only.
        manifestPlaceholders["FIREBASE_COLLECTION"] = "false"
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    buildTypes {
        release {
            manifestPlaceholders["FIREBASE_COLLECTION"] = "true"

            isMinifyEnabled = true
            isShrinkResources = true
            // Readable stack traces in Crashlytics: each release build uploads its mapping.txt. That needs
            // internet; without it, build with `./gradlew --offline ...` (that build's crashes then show
            // obfuscated names in Crashlytics, so a build for QA or Play is made online).
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = !gradle.startParameter.isOffline
            }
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

// A refused or failed upload fails the release build (the plugin throws). This line says in the build log
// which mapping went up: the id is also in the APK, as the string com.google.firebase.crashlytics.mapping_file_id.
tasks.withType<com.google.firebase.crashlytics.buildtools.gradle.tasks.UploadMappingFileTask>().configureEach {
    val idFile = mappingFileIdFile
    val mapping = mergedMappingFile
    doLast {
        val r8Id = mapping.get().asFile.useLines { lines -> lines.take(20).firstOrNull { "pg_map_id" in it } }?.substringAfter(": ")
        logger.lifecycle("Crashlytics mapping uploaded: mapping_file_id ${idFile.get().asFile.readText()}, R8 map id $r8Id")
    }
}

// The mediation adapters still ask for the old ads SDK; the Next-Gen SDK brings the classes they need.
configurations.configureEach {
    exclude(group = "com.google.android.gms", module = "play-services-ads")
    exclude(group = "com.google.android.gms", module = "play-services-ads-lite")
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

    // Firebase Analytics, Crashlytics and push messages
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.messaging)

    // Google Play in-app update
    implementation(libs.play.app.update)

    // Ads (ads/): Remote Config holds the ads JSON, UMP asks for consent. As in the other JH apps.
    implementation(libs.ads.mobile.sdk)
    implementation(libs.firebase.config)
    implementation(libs.user.messaging.platform)
    implementation(libs.shimmer)

    // AdMob mediation, the same adapters as in All Media Player
    implementation("com.unity3d.ads:unity-ads:4.21.0")
    implementation("com.google.ads.mediation:unity:4.21.0.0")
    implementation("com.google.ads.mediation:mintegral:17.1.81.1")
    implementation("com.google.ads.mediation:pangle:8.4.0.5.0")
    implementation("com.google.ads.mediation:facebook:6.22.0.1")
    implementation("com.google.ads.mediation:applovin:13.6.4.2")
    implementation("com.yandex.ads.adapter:admob-mobileads:8.6.0.0")

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
