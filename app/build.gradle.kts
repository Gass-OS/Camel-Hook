plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildNativeCore by tasks.registering(Exec::class) {
    val outDir = file("src/main/jniLibs/arm64-v8a")
    doFirst { outDir.mkdirs() }
    commandLine(
        "clang", "--target=aarch64-linux-android28",
        "-shared", "-fPIC", "-O2",
        "-Wl,-z,max-page-size=16384",
        "src/main/cpp/camel_core.c",
        "-landroid", "-llog", "-laaudio",
        "-o", "${outDir.absolutePath}/libcamel_core.so"
    )
}

val buildSysvShmStub by tasks.registering(Exec::class) {
    val outDir = file("src/main/jniLibs/arm64-v8a")
    doFirst { outDir.mkdirs() }
    commandLine(
        "clang", "--target=aarch64-linux-android28",
        "-shared", "-fPIC", "-O2",
        "-Wl,-z,max-page-size=16384",
        "src/main/cpp/sysvshm_stub.c",
        "-o", "${outDir.absolutePath}/libandroid-sysvshm.so"
    )
}

tasks.named("preBuild") {
    dependsOn(buildNativeCore, buildSysvShmStub)
}

android {
    namespace = "com.camelos.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.camelos.app"
        minSdk = 28
        targetSdk = 28
        versionCode = 1
        versionName = "0.1-alpha"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":winehub"))
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.webkit:webkit:1.12.1")
}

tasks.register<Copy>("copyApkToDownload") {
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into("/sdcard/Download")
    rename { "CamelOS-debug.apk" }
}

tasks.configureEach {
    if (name == "assembleDebug") {
        finalizedBy("copyApkToDownload")
    }
}
