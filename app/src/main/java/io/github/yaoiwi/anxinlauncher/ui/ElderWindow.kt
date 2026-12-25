package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.graphics.drawable.toDrawable

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.yaoiwi.anxinlauncher.ElderGuard
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 统一开启 edge-to-edge，并按深浅色设置状态栏/导航栏图标与窗口底色。
 *
 * Android 15（targetSdk 35+）已强制 edge-to-edge；低版本也统一开启，
 * 这样「安全区 padding」在各版本表现一致，不会出现双重留白。
 * 界面根布局需自行使用 safeDrawingPadding 避开状态栏、挖孔与手势条。
 */
fun ComponentActivity.enableElderEdgeToEdge(dark: Boolean = false) {
    window.setBackgroundDrawable(
        (if (dark) DarkElderPalette else LightElderPalette).bg.toArgb().toDrawable()
    )
    enableEdgeToEdge(
        statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
    )
}

/** 当前系统是否处于深色模式（v0.11.0：「跟随系统」用，不依赖 Activity 重建也能判断） */
fun Context.isSystemDarkMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

/** v0.11.0：按「跟随系统 / 浅色 / 深色」设置解析当前是否深色 */
fun Context.resolveElderDark(mode: String): Boolean =
    ElderGuard.isDarkTheme(mode, isSystemDarkMode())

/**
 * 安心桌面统一主题：同时提供语义色板（LocalElderPalette）与 Miuix 配色（组件/弹窗用）。
 * 长辈桌面、子女设置、PIN 门和弹窗都必须包在这一层里，深色模式才会整页一致。
 */
@Composable
fun ElderTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) DarkElderPalette else LightElderPalette
    val controller = remember(dark) {
        ThemeController(colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    val view = LocalView.current
    // 切换深浅色时同步系统栏图标与窗口底色：深色背景用浅色图标，浅色背景用深色图标
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.setBackgroundDrawable(
            (if (dark) DarkElderPalette else LightElderPalette).bg.toArgb().toDrawable()
        )
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalElderPalette provides palette) {
        MiuixTheme(controller = controller) { content() }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
