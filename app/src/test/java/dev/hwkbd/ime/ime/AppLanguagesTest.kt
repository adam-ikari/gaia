package dev.hwkbd.ime.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 按应用语言的优先级矩阵。
 *
 * 只管「应用」这一档:字段类型默认(邮箱 = 英文)与密码框在调用方更早处理,
 * 不在这里判。这三条模式与 brain 里「按应用记忆语言」的决定一一对应。
 */
class AppLanguagesTest {

    @Test
    fun `关闭时不按应用动语言`() {
        assertNull(AppLanguages.resolve(AppLanguageMode.OFF, configured = "en", last = "zh"))
        assertNull(AppLanguages.resolve(AppLanguageMode.OFF, configured = null, last = null))
    }

    @Test
    fun `默认语言模式只用配置值`() {
        assertEquals("en", AppLanguages.resolve(AppLanguageMode.DEFAULT, configured = "en", last = "zh"))
        assertNull(AppLanguages.resolve(AppLanguageMode.DEFAULT, configured = null, last = "zh"))
    }

    @Test
    fun `恢复模式优先上次再回退配置`() {
        assertEquals("zh", AppLanguages.resolve(AppLanguageMode.LAST, configured = "en", last = "zh"))
        assertEquals("en", AppLanguages.resolve(AppLanguageMode.LAST, configured = "en", last = null))
        assertNull(AppLanguages.resolve(AppLanguageMode.LAST, configured = null, last = null))
    }

    @Test
    fun `未知或缺失的模式按默认档处理`() {
        assertEquals(AppLanguages.DEFAULT_MODE, AppLanguageMode.byId(null))
        assertEquals(AppLanguages.DEFAULT_MODE, AppLanguageMode.byId("garbage"))
        assertEquals(AppLanguageMode.OFF, AppLanguageMode.byId("off"))
    }
}
