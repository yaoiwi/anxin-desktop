package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.5.4：首次使用权限清单与授权结果推导 */
class ElderPermissionsTest {

    @Test
    fun `权限清单_Android13以下不含通知权限`() {
        assertEquals(5, ElderPermissions.itemsFor(26).size)
        assertEquals(6, ElderPermissions.itemsFor(33).size)
        assertFalse(ElderPermissions.itemsFor(32).any { it.key == "notification" })
        assertTrue(ElderPermissions.itemsFor(33).any { it.key == "notification" })
    }

    @Test
    fun `一次请求_汇总全部支持权限且不重复`() {
        val p26 = ElderPermissions.allPermissions(26)
        assertEquals(5, p26.size)
        assertEquals(5, p26.toSet().size)
        assertFalse(android.Manifest.permission.POST_NOTIFICATIONS in p26)

        val p33 = ElderPermissions.allPermissions(33)
        assertEquals(6, p33.size)
        assertEquals(6, p33.toSet().size)
        assertTrue(android.Manifest.permission.POST_NOTIFICATIONS in p33)
    }

    @Test
    fun `授权结果_全部允许时开启一键直拨与SOS短信`() {
        val status = ElderPermissions.allPermissions(33).associateWith { true }
        val outcome = ElderPermissions.evaluate(33, status)
        assertTrue(outcome.directDial)
        assertTrue(outcome.sosAutoSms)
        assertEquals(6, outcome.grantedCount)
        assertEquals(6, outcome.totalCount)
    }

    @Test
    fun `授权结果_部分允许时仅在对应权限就绪`() {
        val status = mapOf(
            android.Manifest.permission.SEND_SMS to true,
            android.Manifest.permission.CALL_PHONE to false,
        )
        val outcome = ElderPermissions.evaluate(33, status)
        assertFalse(outcome.directDial)
        assertTrue(outcome.sosAutoSms)
        assertEquals(1, outcome.grantedCount)
        assertEquals(6, outcome.totalCount)

        val none = ElderPermissions.evaluate(26, emptyMap())
        assertFalse(none.directDial)
        assertFalse(none.sosAutoSms)
        assertEquals(0, none.grantedCount)
        assertEquals(5, none.totalCount)
    }

    @Test
    fun `单项状态_按权限判定`() {
        val status = mapOf(android.Manifest.permission.CALL_PHONE to true)
        assertTrue(ElderPermissions.isGranted(ElderPermissions.CALL, status))
        assertFalse(ElderPermissions.isGranted(ElderPermissions.LOCATION, status))
        assertFalse(ElderPermissions.isGranted(ElderPermissions.DEFAULT_SIM, status))
        assertTrue(
            ElderPermissions.isGranted(
                ElderPermissions.DEFAULT_SIM,
                mapOf(android.Manifest.permission.READ_PHONE_STATE to true),
            )
        )
    }
}
