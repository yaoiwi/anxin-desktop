package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper

/**
 * 手电筒（v0.4.0）：CameraManager 闪光灯开关，不需要 CAMERA 权限（API 23+ 的
 * setTorchMode 就是免权限设计的）。参考乐龄桌面/BaldPhone 的手电筒磁贴：
 * 点一下开、再点一下关，状态用系统 TorchCallback 回调跟踪，避免状态错位。
 */
object ElderTorch {
    @Volatile private var cameraId: String? = null
    @Volatile private var on: Boolean = false
    @Volatile private var listening: Boolean = false

    /** 这台手机有没有闪光灯（无闪光灯设备上磁贴会在桌面过滤时隐藏） */
    fun hasFlash(context: Context): Boolean = findCameraId(context) != null

    fun isOn(): Boolean = on

    /**
     * 切换手电筒。返回三态：
     *  - true：已切换，现在开着
     *  - false：已切换，现在关着
     *  - null：没有闪光灯 / 相机被占用，切换失败
     */
    fun toggle(context: Context): Boolean? {
        val id = findCameraId(context) ?: return null
        val target = !on
        return try {
            val manager = context.applicationContext.getSystemService(CameraManager::class.java)
            manager.setTorchMode(id, target)
            on = target
            target
        } catch (_: Throwable) { null }
    }

    /** 桌面退出时关灯兜底：老人忘了关手电筒，回桌面后系统层不自动灭，这里不做强杀（尊重用户手动控制） */
    private fun findCameraId(context: Context): String? {
        val appContext = context.applicationContext
        cameraId?.let { return it }
        return try {
            val manager = appContext.getSystemService(CameraManager::class.java)
            val id = manager.cameraIdList.firstOrNull { cid ->
                manager.getCameraCharacteristics(cid)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cameraId = id
            registerListener(appContext)
            id
        } catch (_: Throwable) { null }
    }

    /** 用系统 TorchCallback 跟踪物理状态：外部（通知栏/其他 App）关灯后，本地状态不会错位 */
    private fun registerListener(appContext: Context) {
        if (listening) return
        try {
            val manager = appContext.getSystemService(CameraManager::class.java) ?: return
            manager.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(id: String, enabled: Boolean) {
                        if (id == cameraId) on = enabled
                    }
                },
                Handler(Looper.getMainLooper()),
            )
            listening = true
        } catch (_: Throwable) { /* 个别 ROM 不支持回调时，状态以本 App 最近一次操作为准 */ }
    }
}
