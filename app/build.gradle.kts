plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// CI, GitHub run numarasını VERSION_CODE olarak verir. Lokal build'de 1.
val ciVersionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
val signingStoreFile: String? = System.getenv("SIGNING_STORE_FILE")
val signingPassword: String? = System.getenv("SIGNING_STORE_PASSWORD")

android {
    namespace = "com.alper.trashphotos"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.alper.trashphotos"
        minSdk = 30 // MediaStore.createTrashRequest için
        targetSdk = 35
        versionCode = ciVersionCode
        versionName = "1.0.$ciVersionCode"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    androidResources {
        noCompress += "tflite"
    }

    signingConfigs {
        create("release") {
            if (signingStoreFile != null) {
                storeFile = file(signingStoreFile)
                storePassword = signingPassword
                keyAlias = "trashphotos"
                keyPassword = signingPassword
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        debug {
            // Sanal cihazda denemek için; release yalnız arm64 kalır.
            ndk { abiFilters += "x86_64" }
        }
        release {
            isMinifyEnabled = false
            signingConfig = if (signingStoreFile != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Room
    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    // Görsel yükleme
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Arka plan tarama
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // On-device bundled ML Kit (tamamen offline)
    implementation("com.google.android.gms:play-services-tasks:18.2.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    testImplementation("junit:junit:4.13.2")
}
