import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// 签名：环境变量（CI）> keystore.properties（本地）> debug 兜底
val signingProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: signingProps.getProperty(prop)?.takeIf { it.isNotBlank() }

// 安心桌面 / AnxinLauncher（长辈桌面）独立源码工程 0.6.0
// 包名 io.github.yaoiwi.anxinlauncher，无 root / 无 Xposed / 无网络依赖
val appVersionCode = 17
val appVersionName = "0.6.0"

val storePath = signingValue("KEYSTORE_FILE", "storeFile")
val storePwd = signingValue("KEYSTORE_PASSWORD", "storePassword")
val signingAlias = signingValue("KEY_ALIAS", "keyAlias")
val signingKeyPwd = signingValue("KEY_PASSWORD", "keyPassword")
val releaseStore = storePath?.let { rootProject.file(it) }?.takeIf { it.exists() }
val hasReleaseSigning = releaseStore != null && storePwd != null && signingAlias != null && signingKeyPwd != null

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.yaoiwi.anxinlauncher"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.yaoiwi.anxinlauncher"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        // 只带主流手机 ABI，避免内置语音库把 APK 撑大；模拟器 x86 不参与发布包
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseStore
                storePassword = storePwd
                keyAlias = signingAlias
                keyPassword = signingKeyPwd
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release")
                            else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    packaging {
        resources.excludes += listOf("META-INF/*.kotlin_module")
    }
}

// Compose AAR 元数据版本校验（用较低 AGP 编译高版本 Compose 时跳过）
tasks.matching { it.name.startsWith("check") && it.name.endsWith("AarMetadata") }
    .configureEach { enabled = false }

dependencies {
    // Miuix（HyperOS 风格组件库）+ Compose；桌面版只用基础 UI，无 Xposed / Shizuku
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")
    implementation("org.jetbrains.compose.runtime:runtime-android:1.12.0")
    implementation("org.jetbrains.compose.foundation:foundation-android:1.12.0")
    implementation("org.jetbrains.compose.ui:ui-android:1.12.0")
    implementation("org.jetbrains.compose.animation:animation-android:1.12.0")
    implementation("androidx.activity:activity-compose:1.13.0")

    // JSON 解析（配置读写）
    implementation("org.json:json:20240303")

    // v0.6.0 内置离线中文语音识别（语音找人不再依赖系统语音引擎）
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("com.alphacephei:vosk-android:0.3.47@aar")

    testImplementation("junit:junit:4.13.2")
}
