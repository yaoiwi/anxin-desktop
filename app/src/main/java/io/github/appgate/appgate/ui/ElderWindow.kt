package io.github.appgate.appgate.ui

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * 统一开启 edge-to-edge，并把状态栏/导航栏图标固定为深色（适合白底界面）。
 *
 * Android 15（targetSdk 35+）已强制 edge-to-edge；低版本也统一开启，
 * 这样「安全区 padding」在各版本表现一致，不会出现双重留白。
 * 界面根布局需自行使用 safeDrawingPadding 避开状态栏、挖孔与手势条。
 */
fun ComponentActivity.enableElderEdgeToEdge() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
    )
}
