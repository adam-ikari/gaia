package dev.hwkbd.ime.settings

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import dev.hwkbd.ime.R
import dev.hwkbd.ime.ime.AppLanguages
import dev.hwkbd.ime.service.ImeService

/**
 * 设置页的唯一声明源。
 *
 * 原来的来源是 `res/xml/prefs.xml` + `PreferenceFragmentCompat`。换成 Compose 后
 * 把清单搬进 Kotlin：键、默认值、文案资源 id 住在一起，`SettingsSpecTest` 拿它和
 * [ImeService] 实际读取的键对账，漏一项就会红。
 *
 * 默认值不是照抄旧的 XML：`fly_threshold` 那里 XML 写的是 `"40"`，而运行时的
 * [ImeService.FLY_THRESHOLD_DEFAULT] 是 `"160"`，40 不在档位表里，旧界面因此显示空摘要。
 * 这里以运行时值为准，界面如实反映输入法真正用的档位。
 */
sealed interface SettingItem {
    val key: String

    @get:StringRes
    val titleRes: Int
}

data class SwitchSetting(
    override val key: String,
    @StringRes override val titleRes: Int,
    @StringRes val summaryRes: Int? = null,
    val default: Boolean,
) : SettingItem

data class ListSetting(
    override val key: String,
    @StringRes override val titleRes: Int,
    val default: String,
    @ArrayRes val entriesRes: Int,
    @ArrayRes val valuesRes: Int,
) : SettingItem

/** 可点的入口（调试页、词库操作、关于、许可）。 */
data class ActionSetting(
    override val key: String,
    @StringRes override val titleRes: Int,
) : SettingItem

/** 不可点的说明项，只有标题和正文。 */
data class InfoSetting(
    override val key: String,
    @StringRes override val titleRes: Int,
    @StringRes val bodyRes: Int,
) : SettingItem

data class SettingsSection(
    @StringRes val titleRes: Int,
    val items: List<SettingItem>,
)

object SettingsSpec {

    val sections = listOf(
        SettingsSection(
            titleRes = R.string.titan2_fn_hint_title,
            items = listOf(
                InfoSetting(
                    key = "titan2_fn_hint",
                    titleRes = R.string.titan2_fn_hint_title,
                    bodyRes = R.string.titan2_fn_hint_body,
                ),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_general,
            items = listOf(
                ListSetting(
                    key = ImeService.PREF_THEME,
                    titleRes = R.string.pref_theme,
                    default = "obsidian",
                    entriesRes = R.array.theme_entries,
                    valuesRes = R.array.theme_values,
                ),
                SwitchSetting(
                    key = ImeService.PREF_FULLWIDTH,
                    titleRes = R.string.pref_fullwidth,
                    default = true,
                ),
                SwitchSetting(
                    key = ImeService.PREF_LONGPRESS_L2,
                    titleRes = R.string.pref_longpress_l2,
                    summaryRes = R.string.pref_longpress_l2_desc,
                    default = true,
                ),
                SwitchSetting(
                    key = ImeService.PREF_VOICE_INPUT,
                    titleRes = R.string.pref_voice_input,
                    summaryRes = R.string.pref_voice_input_desc,
                    default = false,
                ),
                SwitchSetting(
                    key = ImeService.PREF_ENTER_SEND_WECHAT,
                    titleRes = R.string.pref_enter_send_wechat,
                    summaryRes = R.string.pref_enter_send_wechat_desc,
                    default = false,
                ),
                SwitchSetting(
                    key = ImeService.PREF_SWIPE_PAGE,
                    titleRes = R.string.pref_swipe_page,
                    default = true,
                ),
                SwitchSetting(
                    key = ImeService.PREF_HAPTIC,
                    titleRes = R.string.pref_haptic,
                    summaryRes = R.string.pref_haptic_desc,
                    default = true,
                ),
                ListSetting(
                    key = ImeService.PREF_FLY_THRESHOLD,
                    titleRes = R.string.pref_fly_threshold,
                    default = ImeService.FLY_THRESHOLD_DEFAULT,
                    entriesRes = R.array.fly_threshold_entries,
                    valuesRes = R.array.fly_threshold_values,
                ),
                ListSetting(
                    key = ImeService.PREF_PAGE_THRESHOLD,
                    titleRes = R.string.pref_page_threshold,
                    default = "normal",
                    entriesRes = R.array.page_threshold_entries,
                    valuesRes = R.array.page_threshold_values,
                ),
                ListSetting(
                    key = ImeService.PREF_KEY_GATE_MS,
                    titleRes = R.string.pref_key_gate,
                    default = ImeService.KEY_GATE_MS_DEFAULT,
                    entriesRes = R.array.key_gate_entries,
                    valuesRes = R.array.key_gate_values,
                ),
                SwitchSetting(
                    key = ImeService.PREF_PAGE_REVERSE,
                    titleRes = R.string.pref_page_reverse,
                    default = false,
                ),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_apps,
            items = listOf(
                ListSetting(
                    key = AppLanguages.PREF_MODE,
                    titleRes = R.string.pref_app_lang_mode,
                    default = AppLanguages.DEFAULT_MODE.id,
                    entriesRes = R.array.app_lang_mode_entries,
                    valuesRes = R.array.app_lang_mode_values,
                ),
                ActionSetting(key = "app_languages", titleRes = R.string.pref_app_languages),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_keys,
            items = listOf(
                InfoSetting(
                    key = "select_keys",
                    titleRes = R.string.pref_select_keys,
                    bodyRes = R.string.select_keys_summary,
                ),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_dict,
            items = listOf(
                ActionSetting(key = "dict_reset", titleRes = R.string.pref_dict_reset),
                ActionSetting(key = "dict_stats", titleRes = R.string.pref_dict_stats),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_dev,
            items = listOf(
                ActionSetting(key = "playground", titleRes = R.string.playground_title),
                ActionSetting(key = "probe", titleRes = R.string.pref_probe),
                ActionSetting(key = "about", titleRes = R.string.pref_about),
            ),
        ),
        SettingsSection(
            titleRes = R.string.pref_category_licenses,
            items = listOf(
                ActionSetting(key = "licenses", titleRes = R.string.pref_licenses),
            ),
        ),
    )

    val allItems: List<SettingItem> = sections.flatMap { it.items }

    /** 会被写回 SharedPreferences 的键；说明项和入口项不在其中。 */
    val persistedKeys: Set<String> = allItems
        .filterIsInstance<SwitchSetting>()
        .map { it.key }
        .toSet() + allItems.filterIsInstance<ListSetting>().map { it.key }.toSet()
}
