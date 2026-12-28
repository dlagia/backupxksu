package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset

class SulogHelperTest {

    @Test
    fun timestampIsWallClock() {
        assertEquals(
            "2026-12-27 17:23:45",
            parseSulogTimestampText("1798363425123456789", ZoneOffset.ofHours(8)),
        )
    }

    @Test
    fun uptimeAndGarbageHaveNoDate() {
        // 86400000000000: one day of uptime, as logged by older kernels
        listOf(null, "", "-1", "invalid", "86400000000000", "18446744073709551615").forEach {
            assertNull(parseSulogTimestampText(it, ZoneOffset.UTC))
        }
    }
}
