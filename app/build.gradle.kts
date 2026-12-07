plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "top.rpone.qinlinopen"
    compileSdk = 36
    defaultConfig {
        applicationId = "top.rpone.qinlinopen"
        minSdk = 24
        targetSdk = 36
        versionCode = 12
        versionName = "1.8.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 发布签名：仓库里不放密钥。需要正式签名时通过 gradle.properties / 环境变量提供：
    //   sfp.keystore / SFP_KEYSTORE                 密钥库路径
    //   sfp.keystorePassword / SFP_KEYSTORE_PASSWORD 密钥库口令
    //   sfp.keyAlias / SFP_KEY_ALIAS                别名（默认 sfpopen）
    //   sfp.keyPassword / SFP_KEY_PASSWORD          别名口令
    // 未提供时 release 构建为未签名 APK，可直接用 debug 包体验。
    val keystorePath = (findProperty("sfp.keystore") as String?) ?: System.getenv("SFP_KEYSTORE")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storePassword =
                    (findProperty("sfp.keystorePassword") as String?)
                        ?: System.getenv("SFP_KEYSTORE_PASSWORD")
                keyAlias = (findProperty("sfp.keyAlias") as String?) ?: System.getenv("SFP_KEY_ALIAS") ?: "sfpopen"
                keyPassword =
                    (findProperty("sfp.keyPassword") as String?)
                        ?: System.getenv("SFP_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = false
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }
}

kotlin {
    // 本机只有 JDK 21，不强制下载 JDK 17 toolchain，改用 JVM 17 目标字节码
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
