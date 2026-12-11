---
id: per-app-language
title: "按应用默认输入语言"
category: decision
status: active
tags: [ime, language, settings, per-app]
created: "2026-12-11T08:19:29"
updated: "2026-12-11T08:41:34"
---

<!-- compiled_truth -->
## 决定

- 每个应用可以配一个**默认输入语言**(设置 → 按应用 → 按应用默认语言)。存储是 SharedPreferences 的两个前缀键:`app_lang:<包名>`(配置)、`app_last_lang:<包名>`(上次),见 `ime/AppLanguages.kt`。
- **模式是选项**(`app_lang_mode`,设置项「按应用记忆语言」),默认 `last`:
  - `last`:恢复该应用上次语言,没记录才用配置值;
  - `default`:每次聚焦都套用配置值;
  - `off`:不按应用动语言。
- 语言优先级(2026-12-11 用户定案):**密码框 > 输入框类型默认(邮箱=英文)> 按应用 > 保持当前**。字段类型比应用更具体,所以微信里的邮箱框仍默认英文。
- **只恢复语言**:层、大写、修饰键仍按 2026-10-12「调出即初始态」每次复位。
- 「上次」只在**用户主动切语言**(`ImeController.cycleLanguage`)且切换成功时写入;自动套用(字段默认、密码框、按应用恢复)不写,否则恢复值会被记成用户选择。密码框里被拒绝的切换也不算。
- 设置页改某应用的配置时**清掉同应用的「上次」**,新配置立刻生效。
- 应用列表用 `queryIntentActivities(MAIN/LAUNCHER)`,AndroidManifest 的 `<queries>` 声明启动器 intent,不申请 `QUERY_ALL_PACKAGES`。

## 真机验证(2026-12-11,TTANCN2100002663,Titan 2,debug 包 dev.hwkbd.ime)

- 设置 → 按应用 → 应用列表正常渲染(按显示名排序,带图标,摘要「跟随输入法」)。
- 给 AnyWhere 选 En → 行摘要变 En,`shared_prefs` 里出现 `app_lang:com.cxorz.anywhere=en`。
- 给 `dev.hwkbd.ime` 预置 `app_lang=en`(无上次记录)→ 聚焦实验场输入框,`ni`+空格 得到 `ni `(英文直出):**配置值作为首次默认生效**。
- Shift+Space 切回中文 → 写入 `app_last_lang:dev.hwkbd.ime=zh`;重新聚焦后 `ni`+空格 得到 `你`:**「上次」优先于配置**。
- 环境事实(不是功能 bug):设备当前默认输入法一度是 beta 包(`dev.hwkbd.ime.beta`,旧版),切到 debug 包后才测到新代码。
- 测试痕迹已清理:prefs 恢复为原内容,默认输入法还原为 beta。

## 边界与未验证

- `default` / `off` 两档只在单测(`AppLanguagesTest`)覆盖,设备上只点过 `last`(默认档)。
- 没有启动图标的应用不出现在列表里;卸载应用留下的旧键不会被清理。
- 验证用的 APK 为剥掉离线语音模型的 25MB debug 包,语音输入不可用属于测试包限制。
- 单元测试:`AppLanguagesTest`(模式矩阵)、`ImeControllerTest`(回调只在成功切换时发)、`SettingsSpecTest`(键与默认值对账);全量 427 tests 通过,`assembleDebug` / `assembleBeta`(R8)通过。


## Timeline

- time: 2026-12-11T08:19:29
  kind: decision
  summary: "Created this page: 按应用默认输入语言"
  source: "2026-12-11 用户「继续开发针对应用单独设置默认输入语言的功能」；两轮问答定优先级与恢复行为"
  affects: [per-app-language]

- time: 2026-12-11T08:19:42
  kind: decision
  summary: Rewrote compiled_truth to the new best understanding
  source: "2026-12-11 实现落地"
  affects: [per-app-language]

- time: 2026-12-11T08:41:34
  kind: decision
  summary: Rewrote compiled_truth to the new best understanding
  source: "2026-12-11 真机 TTANCN2100002663 验证"
  affects: [per-app-language]

- time: 2026-12-11T08:41:34
  kind: evidence
  summary: "真机 TTANCN2100002663 验证:应用列表渲染、AnyWhere 设 En 写入 prefs、app_lang=en 的首次默认生效(ni+空格→ni )、Shift+Space 写入 app_last_lang=zh 且重新聚焦恢复中文(ni+空格→你)。default/off 两档仅单测覆盖。测试痕迹已清理。"
  source: "adb + uiautomator dump + run-as shared_prefs"
  affects: [per-app-language]
