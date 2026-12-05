plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jlleitschuh.gradle.ktlint")
    id("io.gitlab.arturbosch.detekt")
}

val signingStoreFile = providers.gradleProperty("PARY_STORE_FILE").orNull
    ?: System.getenv("PARY_STORE_FILE")
val signingStorePassword = providers.gradleProperty("PARY_STORE_PASSWORD").orNull
    ?: System.getenv("PARY_STORE_PASSWORD")
val signingKeyAlias = providers.gradleProperty("PARY_KEY_ALIAS").orNull
    ?: System.getenv("PARY_KEY_ALIAS")
val signingKeyPassword = providers.gradleProperty("PARY_KEY_PASSWORD").orNull
    ?: System.getenv("PARY_KEY_PASSWORD")
val hasReleaseSigning = !signingStoreFile.isNullOrBlank() &&
    !signingStorePassword.isNullOrBlank() &&
    !signingKeyAlias.isNullOrBlank() &&
    !signingKeyPassword.isNullOrBlank()

// CI artifacts receive monotonically increasing version codes so Android can update them.
val appVersionCode = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull
    ?.toIntOrNull()
    ?.coerceIn(9, 2_100_000_000)
    ?: 9

android {
    namespace = "com.pary.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.pary.app"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 29
        targetSdk = 34
        versionCode = appVersionCode
        versionName = "4.5"
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(signingStoreFile!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Keep the preview installable alongside the stable app without replacing its data.
            applicationIdSuffix = ".preview2"
        }
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}


// Static analysis is introduced in report-only mode first. Existing legacy findings
// are collected without blocking feature work; the baseline will be reduced in audit batches.
ktlint {
    version.set("1.3.1")
    android.set(true)
    ignoreFailures.set(true)
    filter {
        exclude("**/build/**")
    }
}

detekt {
    toolVersion = "1.23.7"
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    ignoreFailures = true
}
