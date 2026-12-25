// 根构建文件：只声明插件版本，具体配置在 app 模块
plugins {
    // 与 Miuix 0.9.4 对齐：它用 Kotlin 2.4.x 编译，低版本编译器读不了它的 metadata
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
