import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

val callProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val callServerUrl = providers.gradleProperty("CALL_SERVER_URL")
    .orElse(callProperties.getProperty("CALL_SERVER_URL", "https://appcamerarealtime.vercel.app")).get()
val cloudinaryApiSecret = providers.gradleProperty("CLOUDINARY_API_SECRET")
    .orElse(callProperties.getProperty("CLOUDINARY_API_SECRET", "")).get()
    .replace("\\", "\\\\").replace("\"", "\\\"")
require(callServerUrl.isEmpty() || callServerUrl.matches(Regex("https://[A-Za-z0-9.-]+(?::[0-9]+)?/?"))) {
    "CALL_SERVER_URL must be an HTTPS origin, e.g. https://cmrrealtime-calls.example.workers.dev"
}

android {
    namespace = "com.locketapp.locket_app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.locketapp.locket_app"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "3.0"
        buildConfigField("String", "CALL_SERVER_URL", "\"${callServerUrl.trimEnd('/')}\"")
        buildConfigField("boolean", "CALL_FORCE_RELAY", providers.gradleProperty("CALL_FORCE_RELAY").orElse("false").get().toBoolean().toString())
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    
    buildTypes {
        debug {
            buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"dtya1hoem\"")
            buildConfigField("String", "CLOUDINARY_API_KEY", "\"262716771653739\"")
            buildConfigField("String", "CLOUDINARY_API_SECRET", "\"$cloudinaryApiSecret\"")
        }
        release {
            buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"dtya1hoem\"")
            buildConfigField("String", "CLOUDINARY_API_KEY", "\"262716771653739\"")
            buildConfigField("String", "CLOUDINARY_API_SECRET", "\"$cloudinaryApiSecret\"")
        }
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    
    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    
    // WebRTC
    implementation("io.getstream:stream-webrtc-android:1.3.10")
    
    // CameraX
    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("androidx.camera:camera-video:1.4.1")
    
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    
    // Media3
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")
    
    // Play Services Auth
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
}
