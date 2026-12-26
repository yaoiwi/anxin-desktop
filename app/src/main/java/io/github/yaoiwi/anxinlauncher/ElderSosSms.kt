package io.github.yaoiwi.anxinlauncher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import java.util.concurrent.atomic.AtomicLong

/**
 * 紧急求助自动短信（v0.5.0 起，默认关闭，需子女显式开启并授予 SEND_SMS / 定位权限）：
 *  - 老人长按 2 秒进紧急求助页时，自动给「管理家人」里最多 3 位有手机号的家人发同一条求助短信；
 *    v0.15.3 起支持子女在「紧急短信接收人」里勾选指定最多 3 位，未指定时沿用「排序最前 3 位」默认规则；
 *  - 位置优先取系统「最后已知位置」（ACCESS_COARSE_LOCATION，不持续定位、不上传），
 *    没有定位权限或没有定位结果时回落到紧急信息卡里的家庭住址；
 *  - v0.15.3：发送时带 sentIntent 结果回执，求助页能区分「已提交发送 / 发送失败（无信号、飞行模式等）」，
 *    不再把「调用了发送接口」当成一定发出去了；短信正文与状态文案均为纯函数，JVM 单测可覆盖。
 */
object ElderSosSms {
    const val MAX_RECIPIENTS = 3
    const val ACTION_SOS_SMS_SENT = "io.github.yaoiwi.anxinlauncher.action.SOS_SMS_SENT"
    const val EXTRA_BATCH_ID = "batchId"
    const val EXTRA_NUMBER_INDEX = "numberIndex"
    /** 部分 ROM 不回调 sentIntent 时的兜底收尾时间，避免状态永远停在「正在发送」 */
    private const val RESULT_TIMEOUT_MS = 30_000L

    /** 两次自动求助短信的最小间隔：防长按抖动/误连按在几秒内重复给多位家人群发 */
    const val RESEND_COOLDOWN_MS = 30_000L

    /** 系统最后已知位置超过此时长视为偏旧，短信里附位置更新时间提醒家属 */
    const val LOCATION_STALE_MS = 30 * 60_000L

    data class SosSmsStatus(val text: String, val isError: Boolean)

    private class Batch(
        val id: Long,
        val expectedRecipients: Int,
        val partsPerRecipient: Int,
    ) {
        val partsDone = IntArray(expectedRecipients)
        val partsOk = IntArray(expectedRecipients)
        var recipientsFinished = 0
        var okRecipients = 0
        var failedRecipients = 0
        var finished = false
        var submittedSync = 0
        var lastStatus: SosSmsStatus? = null
    }

    private val batchSeq = AtomicLong(1L)
    private val reqCodeSeq = java.util.concurrent.atomic.AtomicInteger(10)
    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { Handler(Looper.getMainLooper()) }
    private val lock = Any()
    private var currentBatch: Batch? = null

    /** 求助页状态刷新回调（始终在主线程触发）；离开首页时由调用方置空 */
    @Volatile
    var onStatusUpdate: ((SosSmsStatus) -> Unit)? = null

    fun hasSmsPermission(context: Context): Boolean = try {
        context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun formatLocation(lat: Double, lon: Double): String =
        "当前位置：https://uri.amap.com/marker?position=$lon,$lat"

    /** 位置过旧时如实附上位置时间，避免家属把几小时前的坐标当成老人此刻所在位置 */
    fun formatLocationWithFreshness(lat: Double, lon: Double, fixTimeMs: Long, nowMs: Long): String {
        val base = formatLocation(lat, lon)
        val age = nowMs - fixTimeMs
        if (fixTimeMs <= 0L || age !in (LOCATION_STALE_MS + 1L)..Long.MAX_VALUE) return base
        val hm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINESE)
            .format(java.util.Date(fixTimeMs))
        return base + "（该位置更新于 $hm，可能不是最新位置）"
    }

    fun isWithinResendCooldown(lastSentAtMs: Long, nowMs: Long): Boolean =
        lastSentAtMs > 0L && nowMs >= lastSentAtMs && nowMs - lastSentAtMs < RESEND_COOLDOWN_MS

    fun resendCooldownStatus(): SosSmsStatus = SosSmsStatus(
        "30 秒内已发过求助短信，本次不重复群发以免打扰家人；需要紧急帮助请直接点下方电话拨打",
        isError = false,
    )

    /**
     * v0.15.6：冷却期内再次进入求助页时，优先展示本批次真实进度/回执结果（含失败红字告警），
     * 不再用「30 秒内已发过」把「未发出」的紧急警告盖掉；进程重启无内存批次时才显示冷却提示。
     */
    fun cooldownStatus(lastBatchStatus: SosSmsStatus?): SosSmsStatus =
        lastBatchStatus ?: resendCooldownStatus()

    fun composeBody(place: String?): String {
        val base = "紧急求助！我在使用「安心桌面」，请尽快给我打电话或来找我。"
        val tail = place?.trim()?.takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty()
        return base + tail
    }

    private fun hasUsablePhone(c: FamilyContact): Boolean =
        ElderFamily.isValidPhone(c.phone)

    /** 清洗子女勾选的接收人 id：只保留当前存在的联系人 id，去重，最多 3 位（纯函数） */
    fun sanitizeRecipientIds(ids: List<String>, contacts: List<FamilyContact>): List<String> {
        val validIds = contacts.map { it.id }.toSet()
        val out = ArrayList<String>(MAX_RECIPIENTS)
        for (raw in ids) {
            val id = raw.trim()
            if (id.isEmpty() || id !in validIds || id in out) continue
            out.add(id)
            if (out.size >= MAX_RECIPIENTS) break
        }
        return out
    }

    fun parseRecipientIds(raw: String): List<String> =
        raw.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun formatRecipientIds(ids: List<String>): String =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_RECIPIENTS).joinToString(",")

    /** 默认接收人：家人排序最靠前、且手机号合法的最多 3 位（纯函数） */
    fun defaultRecipientContacts(contacts: List<FamilyContact>): List<FamilyContact> =
        contacts.filter { hasUsablePhone(it) }.take(MAX_RECIPIENTS)

    /**
     * 实际生效的接收人（纯函数）：
     *  - 若勾选的 id 能解析出至少 1 位有合法手机号的联系人，按勾选顺序发这几人；
     *  - 若未勾选或勾选的人都被删除/号码失效，安全起见回落到默认前 3 位，绝不让求助短信无人可发。
     */
    fun recipientContacts(contacts: List<FamilyContact>, selectedIdsRaw: String = ""): List<FamilyContact> {
        val ids = sanitizeRecipientIds(parseRecipientIds(selectedIdsRaw), contacts)
        if (ids.isNotEmpty()) {
            val picked = ids.mapNotNull { id -> contacts.firstOrNull { it.id == id } }.filter { hasUsablePhone(it) }
            if (picked.isNotEmpty()) return picked
        }
        return defaultRecipientContacts(contacts)
    }

    fun recipients(contacts: List<FamilyContact>, selectedIdsRaw: String = ""): List<String> =
        recipientContacts(contacts, selectedIdsRaw)
            .map { ElderFamily.normalizePhone(it.phone) }
            .distinct()
            .take(MAX_RECIPIENTS)

    fun recipientSummary(contacts: List<FamilyContact>, selectedIdsRaw: String): String {
        if (contacts.isEmpty()) return "还没添加家人：先添加家人后才能自动发求助短信"
        val ids = sanitizeRecipientIds(parseRecipientIds(selectedIdsRaw), contacts)
        val target = recipientContacts(contacts, selectedIdsRaw)
        if (target.isEmpty()) return "家人都没有有效手机号，无法发送求助短信"
        val names = target.joinToString("、") { it.name }
        return if (ids.isEmpty()) "默认发排序前 ${target.size} 位：$names（点这里指定接收人）"
        else "已指定 ${target.size} 位：$names（点这里修改）"
    }

    // —— 求助页状态文案（纯函数） ——

    fun initialStatus(autoSmsEnabled: Boolean, permissionGranted: Boolean, targetCount: Int): SosSmsStatus = when {
        !autoSmsEnabled -> SosSmsStatus("自动求助短信未开启：紧急时请直接拨打 120/110 或下方家人电话", false)
        !permissionGranted -> SosSmsStatus("「发送短信」权限未允许，求助短信发不出！请直接点下方家人电话拨打", true)
        targetCount <= 0 -> SosSmsStatus("没有可接收求助短信的家人手机号！请直接拨打 120/110 或紧急电话", true)
        else -> SosSmsStatus("正在给 $targetCount 位家人发送求助短信…紧急时请同时拨打 120/110", false)
    }

    fun afterResultsStatus(expected: Int, ok: Int, failed: Int, timedOut: Boolean = false): SosSmsStatus = when {
        expected <= 0 -> SosSmsStatus("没有可接收求助短信的家人手机号！请直接拨打紧急电话", true)
        ok <= 0 -> SosSmsStatus("求助短信未能发出（可能无信号、飞行模式或欠费），请直接点下方家人电话拨打！", true)
        failed > 0 || timedOut ->
            SosSmsStatus("部分求助短信未确认发出（已提交 $ok/$expected 位），请直接拨打电话确认！", true)
        else -> SosSmsStatus("已尝试给 $expected 位家人提交求助短信，请再直接拨打电话确认是否收到", false)
    }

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
                formatLocationWithFreshness(best.latitude, best.longitude, best.time, System.currentTimeMillis())
            } else null
        } catch (_: Throwable) { null }
    }

    /** 系统 sentIntent 回执到达（同一收件人可能有多条分片，须等该收件人所有分片都回调后再计一次成败） */
    fun onSentResult(batchId: Long, numberIndex: Int, resultCode: Int) {
        onPartResult(batchId, numberIndex, resultCode, isSyncFailure = false)
    }

    private fun onPartResult(batchId: Long, numberIndex: Int, resultCode: Int, isSyncFailure: Boolean) {
        val snapshot: SosSmsStatus? = synchronized(lock) {
            val b = currentBatch ?: return@synchronized null
            if (b.finished || b.id != batchId || numberIndex !in 0 until b.expectedRecipients) return@synchronized null
            if (b.partsDone[numberIndex] >= b.partsPerRecipient) return@synchronized null
            if (isSyncFailure) {
                b.partsDone[numberIndex] = b.partsPerRecipient
            } else {
                b.partsDone[numberIndex]++
                // SmsManager.RESULT_OK = 已交给系统基带；其余错误码（无信号/飞行模式/欠费等）视为未发出
                if (resultCode == android.app.Activity.RESULT_OK) b.partsOk[numberIndex]++
            }
            if (b.partsDone[numberIndex] >= b.partsPerRecipient) {
                b.recipientsFinished++
                if (!isSyncFailure && b.partsOk[numberIndex] == b.partsPerRecipient) b.okRecipients++
                else b.failedRecipients++
            }
            if (b.recipientsFinished >= b.expectedRecipients) {
                b.finished = true
                val final = afterResultsStatus(b.expectedRecipients, b.okRecipients, b.failedRecipients)
                b.lastStatus = final
                final
            } else null
        }
        if (snapshot != null) notifyStatus(snapshot)
    }

    private fun notifyStatus(status: SosSmsStatus) {
        mainHandler.post { try { onStatusUpdate?.invoke(status) } catch (_: Throwable) {} }
    }

    /**
     * 发送求助短信并返回给求助页立即展示的状态；后续基带发送结果通过 [onStatusUpdate] 异步更新。
     * 返回值类型从 Int 改为 SosSmsStatus（唯一调用方首页已同步更新）。
     */
    fun send(
        context: Context,
        contacts: List<FamilyContact>,
        addressFallback: String?,
        selectedIdsRaw: String = "",
        autoSmsEnabled: Boolean = true,
    ): SosSmsStatus {
        val app = context.applicationContext
        val prefs = ElderPrefs(app)
        val nowMs = System.currentTimeMillis()
        val permissionGranted = hasSmsPermission(app)
        val targets = if (permissionGranted && autoSmsEnabled) recipients(contacts, selectedIdsRaw) else emptyList()
        val initial = initialStatus(autoSmsEnabled, permissionGranted, targets.size)
        if (!autoSmsEnabled || !permissionGranted || targets.isEmpty()) {
            synchronized(lock) { currentBatch = null }
            return initial
        }
        // 冷却期内不取消正在发送的批次跟踪，也不重复群发；继续保留原批次回执更新与真实结果展示
        if (isWithinResendCooldown(prefs.lastSosSmsSentAtMs, nowMs)) {
            return cooldownStatus(synchronized(lock) { currentBatch?.lastStatus })
        }

        val batchId = batchSeq.getAndIncrement()
        val body = composeBody(lastKnownLocationText(app) ?: addressFallback)
        val sms = try {
            app.getSystemService(SmsManager::class.java) ?: @Suppress("DEPRECATION") SmsManager.getDefault()
        } catch (_: Throwable) { null }
        if (sms == null) {
            return afterResultsStatus(targets.size, 0, targets.size)
        }
        val parts = try { sms.divideMessage(body) } catch (_: Throwable) { null }
        if (parts.isNullOrEmpty()) {
            return afterResultsStatus(targets.size, 0, targets.size)
        }
        val batch = Batch(batchId, targets.size, parts.size)
        synchronized(lock) { currentBatch = batch }

        targets.forEachIndexed { index, number ->
            try {
                val sentList = ArrayList<PendingIntent>(parts.size)
                for (p in parts.indices) {
                    sentList.add(
                        PendingIntent.getBroadcast(
                            app,
                            reqCodeSeq.getAndIncrement(),
                            Intent(app, ElderSosSmsSentReceiver::class.java)
                                .setAction(ACTION_SOS_SMS_SENT)
                                .putExtra(EXTRA_BATCH_ID, batchId)
                                .putExtra(EXTRA_NUMBER_INDEX, index),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    )
                }
                if (parts.size == 1) sms.sendTextMessage(number, null, parts[0], sentList[0], null)
                else sms.sendMultipartTextMessage(number, null, parts, sentList, null)
                synchronized(lock) { batch.submittedSync++ }
            } catch (_: Throwable) {
                // 同步抛异常（如权限刚被收回）：直接按该收件人失败计入同一批次
                onPartResult(batchId, index, android.app.Activity.RESULT_CANCELED, isSyncFailure = true)
            }
        }

        // v0.15.6：只有至少一位家人真正提交给了系统发送服务才进入 30 秒冷却；
        // 若全部同步抛异常（一条都没交出去），不写冷却时间，允许老人立刻重试。
        if (batch.submittedSync > 0) {
            try { prefs.lastSosSmsSentAtMs = nowMs } catch (_: Throwable) {}
        }

        // 超时兜底：若 ROM 没回调部分 sentIntent，按未确认收尾，避免界面一直停在「正在发送」
        mainHandler.postDelayed({
            val timeoutStatus: SosSmsStatus? = synchronized(lock) {
                val b = currentBatch
                if (b != null && b.id == batchId && !b.finished) {
                    b.finished = true
                    val pendingRecipients = b.expectedRecipients - b.recipientsFinished
                    val st = afterResultsStatus(
                        b.expectedRecipients, b.okRecipients, b.failedRecipients + pendingRecipients,
                        timedOut = true,
                    )
                    b.lastStatus = st
                    st
                } else null
            }
            if (timeoutStatus != null) notifyStatus(timeoutStatus)
        }, RESULT_TIMEOUT_MS)

        return afterSendSubmittedStatus(batchId)
    }

    private fun afterSendSubmittedStatus(batchId: Long): SosSmsStatus = synchronized(lock) {
        val b = currentBatch
        if (b != null && b.id == batchId) {
            val st = b.lastStatus
                ?: if (b.finished) afterResultsStatus(b.expectedRecipients, b.okRecipients, b.failedRecipients)
                else initialStatus(true, true, b.expectedRecipients)
            b.lastStatus = st
            st
        } else initialStatus(true, true, 0)
    }
}

/** 接收系统短信基带发送结果回执（显式 Intent，不导出，只能由本应用创建的 PendingIntent 触发） */
class ElderSosSmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        val batchId = intent.getLongExtra(ElderSosSms.EXTRA_BATCH_ID, -1L)
        if (batchId <= 0L) return
        val idx = intent.getIntExtra(ElderSosSms.EXTRA_NUMBER_INDEX, -1)
        try { ElderSosSms.onSentResult(batchId, idx, resultCode) } catch (_: Throwable) {}
    }
}
