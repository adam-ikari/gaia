package dev.hwkbd.ime.ime

import android.content.SharedPreferences

/**
 * 按应用记忆语言的模式(设置项「按应用记忆语言」)。
 *
 * - [OFF]:不按应用记忆,语言行为与没有这个功能时一致;
 * - [DEFAULT]:每次聚焦都套用设置里给该应用配的默认语言;
 * - [LAST]:恢复该应用上次用过的语言,没记录过才退回配置的默认值。
 *
 * 密码框强制英文、输入框类型默认语言(邮箱 = 英文)在这三种模式之上都优先,
 * 见 [dev.hwkbd.ime.service.ImeService.onStartInput]。
 */
enum class AppLanguageMode(val id: String) {
    OFF("off"),
    DEFAULT("default"),
    LAST("last");

    companion object {
        /** 未知/缺失一律按默认档,不崩、不静默变成 OFF。 */
        fun byId(id: String?): AppLanguageMode = values().firstOrNull { it.id == id } ?: LAST
    }
}

/**
 * 按应用的语言偏好,存在输入法自己的 SharedPreferences 里。
 *
 * 两份记录分工:
 * - **配置**(`app_lang:<包名>`):设置页里显式选的默认语言,只在没有「上次」时生效
 *   ([AppLanguageMode.LAST])或每次聚焦都生效([AppLanguageMode.DEFAULT]);
 * - **上次**(`app_last_lang:<包名>`):用户在该应用里最后一次手动切换到的语言,
 *   只由 [dev.hwkbd.ime.ime.ImeController.cycleLanguage] 的回调写入 ——
 *   自动套用(字段默认、密码框、本功能自己的恢复)不写,否则会把「恢复」记成「上次」,
 *   这个值就永远停在恢复出来的那个,用户的真实选择被覆盖。
 *
 * 设置页改配置时会清掉同应用的「上次」,否则新配置要等用户下次手动切换才生效。
 */
object AppLanguages {

    /** 模式设置项的键,设置页 [dev.hwkbd.ime.settings.SettingsSpec] 引用它。 */
    const val PREF_MODE = "app_lang_mode"

    private const val CONFIGURED_PREFIX = "app_lang:"
    private const val LAST_PREFIX = "app_last_lang:"

    val DEFAULT_MODE = AppLanguageMode.LAST

    fun mode(prefs: SharedPreferences): AppLanguageMode =
        AppLanguageMode.byId(prefs.getString(PREF_MODE, DEFAULT_MODE.id))

    fun configured(prefs: SharedPreferences, pkg: String): String? =
        prefs.getString(CONFIGURED_PREFIX + pkg, null)

    fun last(prefs: SharedPreferences, pkg: String): String? =
        prefs.getString(LAST_PREFIX + pkg, null)

    /** 写配置;顺带清掉「上次」,让新配置立刻生效。 */
    fun setConfigured(prefs: SharedPreferences, pkg: String, languageId: String?) {
        val editor = prefs.edit().remove(LAST_PREFIX + pkg)
        if (languageId == null) editor.remove(CONFIGURED_PREFIX + pkg)
        else editor.putString(CONFIGURED_PREFIX + pkg, languageId)
        editor.apply()
    }

    fun rememberLast(prefs: SharedPreferences, pkg: String, languageId: String) {
        prefs.edit().putString(LAST_PREFIX + pkg, languageId).apply()
    }

    /**
     * 聚焦该应用时该套用的语言;`null` = 不动当前语言。
     *
     * 纯函数,优先级由它一处承担:`LAST` 有记录用记录、否则用配置;`DEFAULT` 只用配置。
     * 字段类型默认与密码框不在这里判(调用方先处理,它们优先级更高)。
     */
    fun resolve(mode: AppLanguageMode, configured: String?, last: String?): String? = when (mode) {
        AppLanguageMode.OFF -> null
        AppLanguageMode.DEFAULT -> configured
        AppLanguageMode.LAST -> last ?: configured
    }
}
