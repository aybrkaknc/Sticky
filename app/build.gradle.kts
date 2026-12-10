import com.android.build.api.dsl.ApplicationBuildType

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

android {
    val id = project.group.toString()

    namespace = id
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    fun ApplicationBuildType.configureProviders() {
        val contentProviderAuthority = "$id${applicationIdSuffix.orEmpty()}.stickercontentprovider"
        manifestPlaceholders["contentProviderAuthority"] = contentProviderAuthority
        buildConfigField(
            type = "String",
            name = "CONTENT_PROVIDER_AUTHORITY",
            value = "\"${contentProviderAuthority}\""
        )
    }

    defaultConfig {
        applicationId = id
        minSdk = 24
        targetSdk = 36
        versionCode = 5
        versionName = project.version.toString()

        vectorDrawables.useSupportLibrary = true

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    ndkVersion = "27.2.12479018"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    signingConfigs {
        create("release") {
            System.getenv("SIGNING_KEYSTORE_FILE")?.let { keystore ->
                storeFile = file(keystore)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        val label = "Sticky"

        debug {
            versionNameSuffix = "-DEBUG"
            manifestPlaceholders["appName"] = "$label debug"
            applicationIdSuffix = ".debug"

            configureProviders()
        }
        release {
            isMinifyEnabled = false
            versionNameSuffix = "-RELEASE"
            manifestPlaceholders["appName"] = label
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            configureProviders()
        }
    }

    buildFeatures {
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.zip.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    coreLibraryDesugaring(libs.desugaring)

    implementation(projects.backup)

    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.activity.ktx)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.activity)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.material3)
    implementation(libs.material.icons)

    implementation(libs.kotlinx.immutable)

    implementation(libs.room)
    implementation(libs.room.ktx)
    ksp(libs.room.ksp)

    implementation(libs.destinations)
    ksp(libs.destinations.ksp)

    implementation(libs.slf4j.android)

    implementation(libs.glide)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
    implementation(libs.glide.compose)
    ksp(libs.glide.ksp)

    implementation(libs.color.picker)

    implementation(libs.litert)
    implementation(libs.litert.api)
    implementation(libs.litert.gpu)
    implementation(libs.play.services.auth)
    implementation(libs.work.runtime.ktx)

    detektPlugins(libs.detekt.compose)

    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.junit)
    testImplementation(libs.ui.test.junit4)
    debugImplementation(libs.ui.test.manifest)
}

ksp {
    arg("room.schemaLocation", projectDir.resolve("src/main/room/schemas").absolutePath)
    arg("compose-destinations.codeGenPackageName", "com.aybrkaknc.sticky")
}
