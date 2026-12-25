package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.3.0：指定联系人拨号卡、微信卡片 key、首页卡片编辑/删除/排序、微信菜单文本选择纯逻辑测试 */
class ElderContactAndCardsTest {

    @Test
    fun `新内置动作_标签徽标齐全且出现在可添加列表`() {
        assertEquals("找联系人", ElderGuard.tileLabel(ElderGuard.ACTION_CONTACT_PICK) { "错" })
        // v0.7.9：微信语音 / 视频两个通用入口合并成一个「微信通话」
        assertEquals("微信通话", ElderGuard.tileLabel(ElderGuard.ACTION_WX_CALL) { "错" })
        assertEquals("通", ElderGuard.tileBadge(ElderGuard.ACTION_WX_CALL))
        // 旧键只用于迁移，名称也统一显示为微信通话
        assertEquals("微信通话", ElderGuard.tileLabel(ElderGuard.ACTION_WX_VOICE) { "错" })
        assertEquals("微信通话", ElderGuard.tileLabel(ElderGuard.ACTION_WX_VIDEO) { "错" })
        assertEquals("联", ElderGuard.tileBadge(ElderGuard.ACTION_CONTACT_PICK))
        assertTrue(ElderGuard.ACTION_CONTACT_PICK in ElderGuard.ACTION_KEYS)
        assertTrue(ElderGuard.ACTION_WX_CALL in ElderGuard.ACTION_KEYS)
        assertFalse(ElderGuard.ACTION_WX_VOICE in ElderGuard.ACTION_KEYS)
        assertFalse(ElderGuard.ACTION_WX_VIDEO in ElderGuard.ACTION_KEYS)
        assertTrue(ElderGuard.isWeChatKey(ElderGuard.ACTION_WX_CALL))
        assertTrue(ElderGuard.isWeChatKey(ElderGuard.ACTION_WX_VOICE))
        assertFalse(ElderGuard.isWeChatKey(ElderGuard.ACTION_DIAL))
    }

    @Test
    fun `v0_7_9_旧微信语音视频磁贴升级自动合并成一张微信通话`() {
        // 两张旧通用卡合并为一张，位置保留首次出现处，其他卡片不动
        val merged = ElderGuard.migrateLegacyWxTiles(
            listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_WX_VOICE, "com.tencent.mm", ElderGuard.ACTION_WX_VIDEO)
        )
        assertEquals(
            listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_WX_CALL, "com.tencent.mm"),
            merged,
        )
        assertTrue(ElderGuard.isLegacyWxTile(ElderGuard.ACTION_WX_VOICE))
        assertTrue(ElderGuard.isLegacyWxTile(ElderGuard.ACTION_WX_VIDEO))
        assertFalse(ElderGuard.isLegacyWxTile(ElderGuard.ACTION_WX_CALL))

        // 新旧键同时存在也只留一张，规范化不会因旧键被过滤而消失
        val normalized = ElderGuard.normalizeTiles(
            listOf(ElderGuard.ACTION_WX_VOICE, ElderGuard.ACTION_WX_CALL, ElderGuard.ACTION_WX_VIDEO),
            installedPkgs = emptySet(),
            availableActions = setOf(ElderGuard.ACTION_WX_CALL),
        )
        assertEquals(listOf(ElderGuard.ACTION_WX_CALL), normalized)

        // 给具体家人的专属语音 / 视频卡保持原样，不参与合并
        val voiceCard = ElderGuard.wxPersonKey(true, "c1")!!
        val videoCard = ElderGuard.wxPersonKey(false, "c2")!!
        assertEquals(listOf(voiceCard, videoCard), ElderGuard.migrateLegacyWxTiles(listOf(voiceCard, videoCard)))
    }

    @Test
    fun `指定电话卡_key生成解析_非法号码拒绝_规范化保留参数化键`() {
        val key = ElderGuard.callPersonKey("138 0013-8000")
        assertEquals("@action/call_person/13800138000", key)
        assertEquals("13800138000", ElderGuard.callPersonPhone(key!!))
        assertNull(ElderGuard.callPersonKey("12"))
        assertNull(ElderGuard.callPersonPhone("@action/call_person/abc"))
        assertEquals("拨", ElderGuard.tileBadge(key))
        assertEquals("13800138000", ElderGuard.tileLabel(key) { "错" })

        val voiceKey = ElderGuard.wxPersonKey(true, "c1")!!
        val videoKey = ElderGuard.wxPersonKey(false, "c2")!!
        assertEquals(true to "c1", ElderGuard.wxPersonTarget(voiceKey))
        assertEquals(false to "c2", ElderGuard.wxPersonTarget(videoKey))
        assertNull(ElderGuard.wxPersonKey(true, "   "))
        assertNull(ElderGuard.wxPersonTarget(ElderGuard.ACTION_WX_VOICE))

        // 参数化动作即使不在 availableActions 精确集合里也应保留，但非法号码键仍要过滤
        val badKey = "@action/call_person/12"
        val out = ElderGuard.normalizeTiles(
            listOf(key, voiceKey, badKey, "com.tencent.mm", key),
            installedPkgs = setOf("com.tencent.mm"),
            availableActions = emptySet(),
        )
        assertEquals(listOf(key, voiceKey, "com.tencent.mm"), out)
    }

    @Test
    fun `卡片排序_前移后移越界钳制_删除_原位替换与去重`() {
        val base = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "a", "c", "d"), ElderGuard.moveTile(base, "b", -1))
        assertEquals(listOf("a", "b", "d", "c"), ElderGuard.moveTile(base, "c", 1))
        assertEquals(listOf("a", "b", "c", "d"), ElderGuard.moveTile(base, "a", -1))
        assertEquals(listOf("a", "b", "c", "d"), ElderGuard.moveTile(base, "d", 1))
        assertEquals(base, ElderGuard.moveTile(base, "missing", 1))
        assertEquals(listOf("a", "c", "d"), ElderGuard.removeTile(base, "b"))

        assertEquals(listOf("a", "x", "c", "d"), ElderGuard.replaceTile(base, "b", "x"))
        // 新 key 已存在时去重，避免 LazyGrid 重复 key 崩溃
        assertEquals(listOf("a", "c", "d"), ElderGuard.replaceTile(base, "b", "c"))
        assertEquals(base, ElderGuard.replaceTile(base, "b", "  "))
    }

    @Test
    fun `卡片改名_自定义优先_空名回落默认_配置JSON往返保留含特殊符号键的覆盖`() {
        val key = ElderGuard.callPersonKey("13800138000")!!
        var labels = emptyMap<String, String>()
        labels = ElderGuard.updateTileLabel(labels, key, "  闺女  ")
        assertEquals("闺女", ElderGuard.effectiveTileLabel(key, labels) { "默认" })
        assertEquals("默认", ElderGuard.effectiveTileLabel("other", labels) { "默认" })

        labels = ElderGuard.updateTileLabel(labels, key, "   ")
        assertTrue(labels.isEmpty())
        assertEquals("默认", ElderGuard.effectiveTileLabel(key, labels) { "默认" })

        val longLabel = "一二三四五六七八九十甲乙丙丁"
        labels = ElderGuard.updateTileLabel(labels, ElderGuard.ACTION_WX_CALL, longLabel)
        assertEquals(12, labels[ElderGuard.ACTION_WX_CALL]?.length)

        val custom = Config().apply {
            elderTiles = mutableListOf(key, ElderGuard.ACTION_WX_CALL)
            elderTileLabels = labels.toMutableMap()
        }
        val restored = Config.fromJson(custom.toJson().toString())
        assertEquals(custom.elderTiles, restored.elderTiles)
        assertEquals(labels, restored.elderTileLabels)

        val legacy = Config.fromJson(JSONObject().put("v", 12))
        assertTrue(legacy.elderTileLabels.isEmpty())
    }

    @Test
    fun `家人微信备注名_序列化保留_搜索名优先备注名回落姓名`() {
        val c = FamilyContact("id1", "妈妈", "13800138000", "", "老妈（大姨介绍）")
        val restored = ElderFamily.fromJson(ElderFamily.toJson(listOf(c))).first()
        assertEquals(c, restored)
        assertEquals("老妈（大姨介绍）", ElderFamily.wechatSearchName(restored))
        assertEquals("妈妈", ElderFamily.wechatSearchName(c.copy(wechatName = "   ")))
        assertEquals("家人", ElderFamily.wechatSearchName(c.copy(name = " ", wechatName = "")))
    }

    @Test
    fun `微信菜单选择_语音优先语音项_无语音项先进视频弹层_通话特征检测不误伤聊天`() {
        // 老版本菜单：语音、视频并列，直接点语音
        assertEquals("语音通话", WeChatUiLogic.chooseCallMenuLabel(setOf("相册", "视频通话", "语音通话"), voice = true, openedVideoEntry = false))
        // 新版菜单：只有「视频通话」入口，语音尚未展开二级弹层 → 先点「视频通话」
        assertEquals("视频通话", WeChatUiLogic.chooseCallMenuLabel(setOf("相册", "视频通话"), voice = true, openedVideoEntry = false))
        // 已展开二级弹层但还没出现语音文案：返回 null 等下一轮，不再盲点
        assertNull(WeChatUiLogic.chooseCallMenuLabel(setOf("视频通话"), voice = true, openedVideoEntry = true))
        // 视频模式：直接点视频通话 / 视频聊天
        assertEquals("视频通话", WeChatUiLogic.chooseCallMenuLabel(setOf("视频通话", "语音通话"), voice = false, openedVideoEntry = false))
        assertEquals("视频聊天", WeChatUiLogic.chooseCallMenuLabel(setOf("视频聊天"), voice = false, openedVideoEntry = false))

        assertTrue(WeChatUiLogic.isInCall(listOf("正在呼叫...", "取消")))
        assertTrue(WeChatUiLogic.isInCall(listOf("挂断")))
        assertFalse(WeChatUiLogic.isInCall(listOf("妈妈", "今天吃什么", "视频通话", "语音通话")))
    }
}
