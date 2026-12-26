package io.github.yaoiwi.anxinlauncher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.time.LocalDate

/**
 * v0.12.0：短信「报平安 / 找手机」的通知监听服务。
 *
 * 仅在子女开启「短信报平安 / 找手机」并授予通知使用权后工作：
 *  - 只读「系统默认短信应用」的通知，其他应用的通知直接忽略；
 *  - 只认「管理家人」里的号码 / 姓名，陌生人短信一律忽略；
 *  - 报平安：回复电量、充电状态、今天吃药确认情况、家庭住址；
 *  - 找手机：弹全屏提醒并响铃，老人点「找到了」停止。
 */
class ElderRemoteSmsService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val app = applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        if (!prefs.remoteSms) return
        val defaultSms = try { Telephony.Sms.getDefaultSmsPackage(app) } catch (_: Throwable) { null } ?: return
        if (sbn.packageName != defaultSms) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        val parsed = ElderRemoteSms.splitSenderAndBody(title, text) ?: return
        val cmd = ElderRemoteSms.parseCommand(parsed.body) ?: return

        val contacts = try { ElderFamilyStore(app).load() } catch (_: Throwable) { emptyList() }
        val hit = ElderRemoteSms.matchSender(parsed.sender, contacts)
            ?: ElderRemoteSms.matchSender(title, contacts)
            ?: return

        val now = System.currentTimeMillis()
        val dedupe = "${sbn.key.orEmpty()}|${parsed.body}"
        // v0.15.20 修复：旧实现只记最后一条，两位家人 20 秒内先后发指令时第二条会被吞。
        // 改为保留最近 8 条（key, at），同 key 且 20 秒内才视为重复。
        recentKeys.removeAll { now - it.second >= 20_000L }
        val duplicate = recentKeys.any { it.first == dedupe }
        if (duplicate) return
        recentKeys.add(dedupe to now)
        if (recentKeys.size > 8) recentKeys.removeAt(0)

        when (cmd) {
            ElderRemoteSms.Command.STATUS -> handleStatus(app, hit, parsed.sender.ifBlank { title.orEmpty() })
            ElderRemoteSms.Command.FIND -> handleFind(app, hit)
        }
    }

    private fun handleStatus(app: Context, contact: FamilyContact, senderRaw: String) {
        val granted = app.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ElderLog.log(app, "SMS", "收到家人${contact.name}「报平安」，但没有短信权限，无法回复")
            return
        }
        val (battery, charging) = ElderRemoteSms.batteryStatus(app)
        val taken = try { ElderMedsStore(app).takenToday(LocalDate.now().toString()) } catch (_: Throwable) { emptySet() }
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        val address = try { ElderInfoCardStore(app).load().address } catch (_: Throwable) { "" }
        val location = try { ElderSosSms.lastKnownLocationText(app) } catch (_: Throwable) { null }
        val body = ElderRemoteSms.composeStatus(
            nowMs = System.currentTimeMillis(),
            batteryPercent = battery,
            charging = charging,
            meds = meds,
            takenIds = taken,
            address = address,
            locationText = location,
        )
        // v0.15.7：优先回复实际发来「报平安」短信的号码，避免通讯录存的是家人另一号码时回错人
        val replyPhone = ElderRemoteSms.resolveReplyPhone(senderRaw, contact.phone)
        val ok = ElderRemoteSms.sendSms(app, replyPhone, body)
        ElderLog.log(app, "SMS", "收到家人${contact.name}「报平安」，${if (ok) "已回复" else "回复失败"}")
    }

    private fun handleFind(app: Context, contact: FamilyContact) {
        ElderLog.log(app, "SMS", "收到家人${contact.name}「找手机」，开始响铃")
        try { ElderFindPhoneActivity.trigger(app, contact.name) } catch (_: Throwable) {}
    }

    private companion object {
        /** 最近处理的 (去重键, 时间)：20 秒内同键视为系统重复投递 */
        @Volatile private var recentKeys: MutableList<Pair<String, Long>> = mutableListOf()
    }
}
