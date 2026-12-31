package me.weishu.kernelsu.data

import me.weishu.kernelsu.data.model.TemplateInfo
import me.weishu.kernelsu.data.model.rawFlags
import org.junit.Assert.assertEquals
import org.junit.Test

class TemplateFlagsTest {

    @Test
    fun convertsOrdinalsToKernelBits() {
        assertEquals(1L, TemplateInfo().rawFlags())
        assertEquals(0L, TemplateInfo(flags = emptyList()).rawFlags())
        assertEquals(1L, TemplateInfo(flags = listOf(0, 99)).rawFlags())
    }
}
