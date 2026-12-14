plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val appVersionCode = (project.findProperty("lowwater.versionCode") as String?)?.toIntOrNull() ?: 23
val appVersionName = (project.findProperty("lowwater.versionName") as String?) ?: "3.1.0"

val contentSourceDir = layout.projectDirectory.dir("src/main/content")
val runtimeAssetsDir = layout.projectDirectory.dir("src/main/assets")
val generatedContentOutputDir = layout.buildDirectory.dir("generated/source/content/main/kotlin")

val validateContent = tasks.register<ValidateContentTask>("validateContent") {
    group = "verification"
    description = "Validates app/src/main/content/*.json strictly against schema, references, and assets."
    contentDir.set(contentSourceDir)
    assetsDir.set(runtimeAssetsDir)
    stampFile.set(layout.buildDirectory.file("intermediates/content_validation/stamp.txt"))
}

val generateContent = tasks.register<GenerateContentTask>("generateContent") {
    group = "build"
    description = "Generates deterministic typed Kotlin catalog code from app/src/main/content/*.json."
    dependsOn(validateContent)
    contentDir.set(contentSourceDir)
    assetsDir.set(runtimeAssetsDir)
    outputDir.set(generatedContentOutputDir)
}

android {
    namespace = "com.lowwatercounty.game"
    compileSdk = 35

    sourceSets {
        getByName("main") {
            java.srcDir(generateContent.flatMap { it.outputDir })
        }
    }

    defaultConfig {
        applicationId = "com.lowwatercounty.game"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GITHUB_OWNER", "\"Stillalv\"")
        buildConfigField("String", "GITHUB_REPO", "\"lowwater-county\"")
        buildConfigField(
            "String",
            "MANIFEST_PUBLIC_KEY_B64",
            "\"MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE/hOMTRHC5vcTuxK/tqu7g3CiQf23pXOtQrZtkxY4tEoyR9KpP8kOuk1zLihNEse2AlGMzmI9uYkCT8fqOdBQrg==\""
        )
        buildConfigField(
            "String",
            "RELEASE_CERT_SHA256",
            "\"773AABCBD77A6BBD4743EA959532C297474043E33EC8F27DD4DAC357E44773BB\""
        )
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storeType = "PKCS12"
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "lowwater"
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val ksPath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/*.kotlin_module"
            )
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                System.getProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2"
                )
            )
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        disable += setOf("RequestInstallPackagesPolicy", "IconLocation", "IconDipSize", "IconDensities")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

tasks.configureEach {
    if (name == "preBuild" || (name.startsWith("compile") && name.endsWith("Kotlin"))) {
        dependsOn(generateContent)
    }
}
