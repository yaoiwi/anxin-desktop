package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV130LogicTest {

    // ===== 1. 桌面崩溃兜底 =====

    @Test
    fun crashRestart_allowsFirstAndAfter60s_butBlocksLoop() {
        assertTrue(ElderCrashGuard.shouldRestart(0L, 100_000L))
        assertTrue(ElderCrashGuard.shouldRestart(10_000L, 70_000L))
        assertFalse(ElderCrashGuard.shouldRestart(10_000L, 69_999L))
        assertFalse(ElderCrashGuard.shouldRestart(20_000L, 10_000L))
    }

    @Test
    fun crashDescribe_capsLengthAndIncludesClass() {
        val e = IllegalStateException("测试异常")
        val d = ElderCrashGuard.describe(e)
        assertTrue(d.startsWith("java.lang.IllegalStateException: 测试异常"))
        val huge = RuntimeException("x".repeat(5000))
        assertTrue(ElderCrashGuard.describe(huge).length <= 800)
    }

    @Test
    fun crashNoticeText_mentionsRecorded() {
        assertTrue(ElderCrashGuard.noticeText(1_700_000_000_000L).contains("意外退出"))
    }

    // ===== 2. 提醒音量与持续震动 =====

    @Test
    fun targetVolume_raisesTo70Percent_neverLowers() {
        assertEquals(11, ElderAlertLogic.targetVolume(15, 0))
        assertEquals(14, ElderAlertLogic.targetVolume(15, 14))
        assertEquals(0, ElderAlertLogic.targetVolume(0, 0))
        assertEquals(5, ElderAlertLogic.targetVolume(0, 5))
        assertEquals(10, ElderAlertLogic.targetVolume(10, 2, 100))
    }

    @Test
    fun shouldRestore_onlyWhenVolumeUntouched() {
        assertTrue(ElderAlertLogic.shouldRestore(11, 11))
        assertFalse(ElderAlertLogic.shouldRestore(5, 11))
        assertFalse(ElderAlertLogic.shouldRestore(5, -1))
    }

    @Test
    fun vibrationPattern_hasOnAndOff() {
        val p = ElderAlertLogic.vibrationPattern()
        assertEquals(3, p.size)
        assertEquals(0L, p[0])
        assertEquals(ElderAlertLogic.VIBRATE_ON_MS, p[1])
        assertEquals(ElderAlertLogic.VIBRATE_OFF_MS, p[2])
    }

    // ===== 7. 锁定桌面布局 & 8. 竖屏策略 =====

    @Test
    fun portraitLock_onlyOnPhonesNotTablets() {
        assertTrue(ElderGuard.shouldLockPortrait(360))
        assertTrue(ElderGuard.shouldLockPortrait(599))
        assertFalse(ElderGuard.shouldLockPortrait(600))
        assertFalse(ElderGuard.shouldLockPortrait(800))
    }

    @Test
    fun lockHomeLayout_savedInBackupAndDefaultsFalse() {
        val base = ElderBackup.BackupData(
            tiles = ElderGuard.DEFAULT_TILES,
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(lockHomeLayout = true),
        )
        val json = ElderBackup.build(base, "2026-12-26 03:00").toString()
        val parsed = ElderBackup.parse(json)
        assertNotNull(parsed)
        assertTrue(parsed!!.prefs.lockHomeLayout)
        assertEquals(8, ElderBackup.BACKUP_VERSION)

        // 旧备份没有 lockHomeLayout 字段时默认 false
        val obj = JSONObject(json)
        obj.getJSONObject("prefs").remove("lockHomeLayout")
        val oldParsed = ElderBackup.parse(obj.toString())
        assertFalse(oldParsed!!.prefs.lockHomeLayout)
    }

    // ===== 4. 设置页搜索 =====

    @Test
    fun settingsSearch_blankShowsEverything() {
        val s = ElderSettingsSearch("   ")
        assertFalse(s.active)
        assertTrue(s.sectionVisible(K_TITLE_AUX, K_AUX_ROWS))
        assertTrue(s.rowVisible(K_QUIET, false))
    }

    private companion object {
        const val K_TITLE_AUX = "长辈辅助"
        const val K_QUIET = "夜间勿扰 夜间 勿扰 晚上 22:00 07:00 推迟"
        val K_AUX_ROWS = listOf(K_QUIET, "吃药 用药")
    }

    @Test
    fun settingsSearch_multiTermAndCaseInsensitive() {
        val s = ElderSettingsSearch(" 夜间 勿扰 ")
        assertTrue(s.active)
        assertTrue(s.matches("夜间勿扰（22:00–07:00）"))
        assertFalse(s.matches("夜间"))
        val pin = ElderSettingsSearch("PIN")
        assertTrue(pin.matches("pin 密码 保护"))
    }

    @Test
    fun settingsSearch_sectionTitleHitShowsAllRowsAndKeywordFilters() {
        val s = ElderSettingsSearch("长辈辅助")
        assertTrue(s.sectionVisible("长辈辅助", K_AUX_ROWS))
        val all = s.sectionAll("长辈辅助")
        assertTrue(all)
        assertTrue(s.rowVisible("完全无关的词", all))

        val quiet = ElderSettingsSearch("夜间勿扰")
        assertFalse(quiet.sectionAll("长辈辅助"))
        assertTrue(quiet.sectionVisible("长辈辅助", K_AUX_ROWS))
        assertTrue(quiet.rowVisible(K_QUIET, false))
        assertFalse(quiet.rowVisible("吃药 用药", false))

        val nothing = ElderSettingsSearch("火星文xyz")
        assertFalse(nothing.sectionVisible("长辈辅助", K_AUX_ROWS))
    }

    @Test
    fun settingsKeywords_coverLockAndEncryption() {
        assertTrue(ElderSettingsSearch("锁定").rowVisible(ElderSettingsKeywords.LOCK_LAYOUT, false))
        assertTrue(ElderSettingsSearch("加密").rowVisible(ElderSettingsKeywords.EXPORT_BACKUP, false))
        assertTrue(ElderSettingsSearch("口令").rowVisible(ElderSettingsKeywords.IMPORT_BACKUP, false))
    }

    // ===== 6. 助手 / 通知使用权掉线黄条 =====

    @Test
    fun needsWeChatHelper_coversWxCallsAndQr() {
        assertFalse(ElderHomeWarnings.needsWeChatHelper(listOf(ElderGuard.ACTION_DIAL)))
        assertTrue(ElderHomeWarnings.needsWeChatHelper(listOf(ElderGuard.ACTION_WX_SCAN)))
        assertTrue(ElderHomeWarnings.needsWeChatHelper(listOf(ElderGuard.ACTION_WX_RECEIVE_QR)))
    }

    @Test
    fun serviceWarnings_onlyWhenConfiguredAndDisconnected() {
        val none = ElderHomeWarnings.serviceWarnings(false, false, false, false, true)
        assertTrue(none.isEmpty())

        // 无障碍开了但服务没连上 -> 提示去无障碍设置
        val acc = ElderHomeWarnings.serviceWarnings(true, true, false, false, true)
        assertEquals(1, acc.size)
        assertEquals(ElderHomeWarnings.TARGET_ACCESSIBILITY, acc[0].target)

        // 从未在系统里开启过无障碍 -> 不在首页反复提示
        assertTrue(ElderHomeWarnings.serviceWarnings(true, false, false, false, true).isEmpty())

        // 短信看护开着但通知使用权没了 -> 提示通知使用权
        val notif = ElderHomeWarnings.serviceWarnings(false, false, false, true, false)
        assertEquals(1, notif.size)
        assertEquals(ElderHomeWarnings.TARGET_NOTIFICATION_ACCESS, notif[0].target)

        // 两项同时掉线 -> 两条都提示
        assertEquals(2, ElderHomeWarnings.serviceWarnings(true, true, false, true, false).size)
    }

    // ===== 9. 备份口令加密 =====

    @Test
    fun passwordValidation_4To6Digits() {
        assertFalse(ElderBackup.isValidPassword(""))
        assertFalse(ElderBackup.isValidPassword("123"))
        assertFalse(ElderBackup.isValidPassword("1234567"))
        assertFalse(ElderBackup.isValidPassword("12a4"))
        assertTrue(ElderBackup.isValidPassword("1234"))
        assertTrue(ElderBackup.isValidPassword("654321"))
    }

    @Test
    fun encryptDecrypt_roundtripAndRandomSalt() {
        val plain = """{"hello":"世界","n":1}"""
        val e1 = ElderBackup.encrypt(plain, "2468")!!
        val e2 = ElderBackup.encrypt(plain, "2468")!!
        assertTrue(ElderBackup.isEncrypted(e1))
        assertFalse(ElderBackup.isEncrypted(plain))
        assertNotEquals(e1, e2)
        assertEquals(plain, ElderBackup.decrypt(e1, "2468"))
        // 加密信封不能被明文解析直接读出来
        assertNull(ElderBackup.parse(e1))
    }

    @Test
    fun decrypt_rejectsWrongPasswordTamperAndBadEnvelope() {
        val plain = """{"a":"hello"}"""
        val enc = ElderBackup.encrypt(plain, "1357")!!
        assertNull(ElderBackup.decrypt(enc, "1358"))
        assertNull(ElderBackup.decrypt(enc, ""))
        assertNull(ElderBackup.encrypt(plain, "12"))
        assertNull(ElderBackup.decrypt("not json", "1357"))
        assertNull(ElderBackup.decrypt(plain, "1357"))

        // 篡改密文 -> AES-GCM 校验失败
        val o = JSONObject(enc)
        val data = o.getString("data")
        val tampered = if (data[0] == 'A') "B" else "A"
        o.put("data", tampered + data.substring(1))
        assertNull(ElderBackup.decrypt(o.toString(), "1357"))

        // 恶意超大迭代次数 -> 直接拒绝，不跑 KDF
        val heavy = JSONObject(enc).put("iterations", 50_000_000)
        assertNull(ElderBackup.decrypt(heavy.toString(), "1357"))

        // 非法算法名 / base64 垃圾
        assertNull(ElderBackup.decrypt(JSONObject(enc).put("cipher", "des").toString(), "1357"))
        assertNull(ElderBackup.decrypt(JSONObject(enc).put("salt", "!!!").toString(), "1357"))
    }

    @Test
    fun parseEncrypted_fullBackupRoundtrip() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_WX_SCAN),
            labels = mapOf(ElderGuard.ACTION_WX_SCAN to "扫码"),
            infoCard = ElderInfoCard(address = "幸福路 18 号"),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(lockHomeLayout = true, fontTier = 2),
        )
        val plain = ElderBackup.build(data, "2026-12-26 03:00").toString()
        val enc = ElderBackup.encrypt(plain, "6688")!!
        val restored = ElderBackup.parseEncrypted(enc, "6688")
        assertNotNull(restored)
        assertEquals("幸福路 18 号", restored!!.infoCard.address)
        assertTrue(restored.prefs.lockHomeLayout)
        assertEquals(2, restored.prefs.fontTier)
        assertNull(ElderBackup.parseEncrypted(enc, "0000"))
    }
}
