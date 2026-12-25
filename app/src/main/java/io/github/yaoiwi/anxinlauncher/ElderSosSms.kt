package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.telephony.SmsManager
import android.widget.Toast

/**
 * 紧急求助自动短信（v0.5.0，默认关闭，需子女显式开启并授予 SEND_SMS / 定位权限）：
 *  - 老人长按 2 秒进紧急求助页时，自动给「管理家人」里最多 3 位有手机号的家人发同一条求助短信；
 *  - 位置优先取系统「最后已知位置」（ACCESS_COARSE_LOCATION，不持续定位、不上传），
 *    没有定位权限或没有定位结果时回落到紧急信息卡里的家庭住址；
 *  - 短信正文与号码清洗为纯函数，JVM 单测可直接覆盖。
 */
object ElderSosSms {
    const val MAX_RECIPIENTS = 3

    fun formatLocation(lat: Double, lon: Double): String =
        "当前位置：https://uri.amap.com/marker?position=$lon,$lat"

    fun composeBody(place: String?): String {
        val base = "紧急求助！我在使用「安心桌面」，请尽快给我打电话或来找我。"
        val tail = place?.trim()?.takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty()
        return base + tail
    }

    fun recipients(contacts: List<FamilyContact>): List<String> =
        contacts.mapNotNull { c -> ElderFamily.normalizePhone(c.phone).takeIf { ElderFamily.isValidPhone(it) } }
            .distinct()
            .take(MAX_RECIPIENTS)

    /** 取最后一次已知位置（不主动发起定位请求，不后台跟踪） */
    fun lastKnownLocationText(context: Context): String? {
        val granted = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val network = try { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (_: Throwable) { null }
            val gps = try { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Throwable) { null }
            val best: Location? = listOfNotNull(network, gps).maxByOrNull { it.time }
            if (best != null && best.latitude in -90.0..90.0 && best.longitude in -180.0..180.0) {
                formatLocation(best.latitude, best.longitude)
            } else null
        } catch (_: Throwable) { null }
    }

    /** 发送求助短信；返回实际发送成功的人数 */
    fun send(context: Context, contacts: List<FamilyContact>, addressFallback: String?): Int {
        val body = composeBody(lastKnownLocationText(context) ?: addressFallback)
        val targets = recipients(contacts)
        if (targets.isEmpty()) return 0
        var sent = 0
        try {
            val sms = context.getSystemService(SmsManager::class.java)
                ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            val parts = sms.divideMessage(body)
            for (number in targets) {
                try {
                    if (parts.size == 1) sms.sendTextMessage(number, null, parts[0], null, null)
                    else sms.sendMultipartTextMessage(number, null, parts, null, null)
                    sent++
                } catch (_: Throwable) { /* 单个号码失败不影响其余家人 */ }
            }
        } catch (_: Throwable) { return 0 }
        if (sent > 0) {
            Toast.makeText(context, "已向 $sent 位家人发送求助短信", Toast.LENGTH_LONG).show()
        }
        return sent
    }
}
