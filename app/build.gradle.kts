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

// 安心桌面 / AnxinLauncher（长辈桌面）独立源码工程 0.14.2
// 包名 io.github.yaoiwi.anxinlauncher，无 root / 无 Xposed；仅手动开启可选天气时联网
val appVersionCode = 75
val appVersionName = "0.15.31"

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

    lint {
        // 版本升级提示（依赖/工具/Gradle）与启动图标形状提示交由人工评审，不作为构建告警；
        // 其余 Lint 警告保持为 0，新代码引入真实问题会直接暴露出来。
        disable += setOf("NewerVersionAvailable", "AndroidGradlePluginVersion", "IconLauncherShape")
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

    testImplementation("junit:junit:4.13.2")
}
