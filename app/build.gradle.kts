import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    buildFeatures {
        buildConfig = true
    }
    namespace = "com.example.nt118_group6_24520696_24521137"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        val networkFile = rootProject.layout.projectDirectory.file("backend/network.json")
        val network = JsonSlurper().parseText(providers.fileContents(networkFile).asText.get()) as Map<*, *>
        for (key in listOf("BACKEND_ORIGIN", "DEPLOYED_BACKEND_ORIGIN", "PROFILE_IMAGE_ORIGIN")) {
            buildConfigField("String", key, JsonOutput.toJson(network[key] as String))
        }
        applicationId = "com.example.nt118_group6_24520696_24521137"
        minSdk = 28
        targetSdk = 37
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
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.navigation.fragment.ktx)
    implementation(libs.navigation.ui.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    implementation(platform("com.google.firebase:firebase-bom:35.1.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.facebook.android:facebook-login:latest.release")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("androidx.activity:activity:1.9.3")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.mapbox.maps:android:11.8.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("com.google.zxing:core:3.5.3")
}
