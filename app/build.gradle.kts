plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.shiguang.ledger"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shiguang.ledger"
        minSdk = 26
        targetSdk = 34
        versionCode = 13
        versionName = "1.10.0"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        // 自用为主：release 直接复用 debug 签名，装得上就行
        create("personal") {
            storeFile = file("${rootDir}/keystore/shiguang.jks")
            storePassword = "shiguang"
            keyAlias = "shiguang"
            keyPassword = "shiguang"
        }
    }

    buildTypes {
        debug {
            // 和 release 用同一把 key，不然覆盖安装会报「签名不一致」
            signingConfig = signingConfigs.getByName("personal")
            // OCR 的 native 库一个 ABI 就 6~11MB：debug 默认只打手机用的 arm64，体积 60MB -> 31MB
            // 要在 x86_64 模拟器上跑，加 -PwithEmulator=true
            ndk {
                abiFilters += if (project.hasProperty("withEmulator")) {
                    listOf("arm64-v8a", "x86_64")
                } else {
                    listOf("arm64-v8a")
                }
            }
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("personal")
            // OCR 的 native 库每个 ABI 就有 10MB+，只留手机用得上的两套
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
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
        // 「我的」页底部要显示版本号，读 BuildConfig.VERSION_NAME
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }

    // 产物按版本号命名：shiguang-v1.10.0-debug.apk / shiguang-v1.10.0-release.apk
    applicationVariants.all {
        val vName = versionName
        val typeName = buildType.name
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            output.outputFileName = "shiguang-v$vName-$typeName.apk"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.navigation:navigation-compose:2.8.4")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // 一键记账：离线中文 OCR（bundled 版，模型内置，不依赖 GMS）
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
