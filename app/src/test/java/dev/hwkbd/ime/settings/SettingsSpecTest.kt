package dev.hwkbd.ime.settings

import dev.hwkbd.ime.service.ImeService
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 设置清单与输入法实际读取的偏好对账。
 *
 * 迁移前清单住在 `res/xml/prefs.xml`，漏一个键的症状是「设置页有开关但输入法不读」。
 * 现在清单住在 [SettingsSpec]，这条断言保证 Compose 页没有把运行时会读的键漏掉。
 */
class SettingsSpecTest {

    @Test
    fun `运行时会读的键都有设置项`() {
        val consumed = setOf(
            ImeService.PREF_THEME,
            ImeService.PREF_FULLWIDTH,
            ImeService.PREF_LONGPRESS_L2,
            ImeService.PREF_VOICE_INPUT,
            ImeService.PREF_ENTER_SEND_WECHAT,
            dev.hwkbd.ime.ime.AppLanguages.PREF_MODE,
            ImeService.PREF_SWIPE_PAGE,
            ImeService.PREF_HAPTIC,
            ImeService.PREF_FLY_THRESHOLD,
            ImeService.PREF_PAGE_THRESHOLD,
            ImeService.PREF_KEY_GATE_MS,
            ImeService.PREF_PAGE_REVERSE,
        )
        assertEquals(consumed, SettingsSpec.persistedKeys)
    }

    @Test
    fun `默认值与输入法侧的兜底一致`() {
        val byKey = SettingsSpec.allItems.associateBy { it.key }
        val expected = mapOf(
            ImeService.PREF_THEME to "obsidian",
            ImeService.PREF_FULLWIDTH to "true",
            ImeService.PREF_LONGPRESS_L2 to "true",
            ImeService.PREF_VOICE_INPUT to "false",
            ImeService.PREF_ENTER_SEND_WECHAT to "false",
            dev.hwkbd.ime.ime.AppLanguages.PREF_MODE to dev.hwkbd.ime.ime.AppLanguages.DEFAULT_MODE.id,
            ImeService.PREF_SWIPE_PAGE to "true",
            ImeService.PREF_HAPTIC to "true",
            ImeService.PREF_FLY_THRESHOLD to ImeService.FLY_THRESHOLD_DEFAULT,
            ImeService.PREF_PAGE_THRESHOLD to "normal",
            ImeService.PREF_KEY_GATE_MS to ImeService.KEY_GATE_MS_DEFAULT,
            ImeService.PREF_PAGE_REVERSE to "false",
        )
        expected.forEach { (key, value) ->
            val actual = when (val item = byKey[key]) {
                is SwitchSetting -> item.default.toString()
                is ListSetting -> item.default
                else -> null
            }
            assertEquals("$key 的默认值", value, actual)
        }
    }
}
