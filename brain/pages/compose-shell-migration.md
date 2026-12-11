---
id: compose-shell-migration
title: "设置/实验场/探测页迁移 Compose"
category: decision
status: active
tags: [ui, compose, settings, probe, playground]
created: "2026-12-01T10:19:21"
updated: "2026-12-02T10:01:34"
---

<!-- compiled_truth -->
范围修正（2026-12-02）：设置页与探测页用 Compose + Material 3；实验场**回退到原 XML/View 实现**，不迁 Compose。

2026-12-01 曾把实验场外壳换成 Compose、九个 EditText 通过 AndroidViewBinding 嵌入。本地编译、417 单测、assembleDebug、adb install 全过，但真机（TTANCN2100002663）验证暴露结构性失效：
- `dumpsys activity top -h` 里九个 EditText 都在、id 也对（app:id/et_playground 等）；
- `uiautomator dump` 里一个都看不到（被 ComposeView 的 accessibility 树吞掉）；
- `dumpsys input_method` 的 mServedView 只到 DecorView[PlaygroundActivity]，不再是 et_playground；harness.focusMainField 的首要判据永远失败；
- 主输入框 bounds 从 y≈354 挪到 y≈102，harness 写死的 tap(700,400) 落空。

E2E 契约要求九个框是顶层 View 体系里的真实 EditText，不是 Compose 里的 interop View —— 于是整页回退。删除 playground_fields.xml 与 ui-viewbinding 依赖，恢复 activity_playground.xml 与原 PlaygroundActivity。回退后 :app:compileDebugKotlin / :app:testDebugUnitTest（417 tests）/ :app:assembleDebug 均通过。

版本仍钉 Kotlin 1.9.24 + Compose compiler 1.5.14 + BOM 2024.02.00。设置页唯一声明源 SettingsSpec.kt，SettingsSpecTest 与 ImeService 读的键/默认值对账。存储仍是 ImeRuntime.prefs。

真机 E2E 尚未跑完：为绕过隧道带宽，测试 APK 剥掉了 160MB 离线语音模型并重新签名（25MB，sha256 50ed4095…），所以设备上语音输入起不来是测试包所致，不是代码回归。隧道在上传第 15 片时再次 530，修复版 APK 还没装到设备；本地全量 APK（252MB，含语音模型）仍在 app/build/outputs/apk/debug/app-debug.apk。


## Timeline

- time: 2026-12-01T10:19:21
  kind: decision
  summary: "Created this page: 设置/实验场/探测页迁移 Compose"
  source: "2026-12-01 用户要求用现代 UI 栈重写界面；范围选三个普通 Activity"
  affects: [compose-shell-migration]

- time: 2026-12-01T10:19:30
  kind: decision
  summary: Rewrote compiled_truth to the new best understanding
  source: "2026-12-01 迁移落地与验证"
  affects: [compose-shell-migration]

- time: 2026-12-02T09:27:59
  kind: reversal
  summary: "2026-12-02 真机推翻实验场的 AndroidViewBinding 方案：九个 EditText 在 View 树里存在、uiautomator dump 却完全看不到，mServedView 只到 DecorView，主输入框 bounds 从 y≈354 挪到 y≈102。实验场整页回退到原 XML/View 实现；Compose 只保留设置页与探测页。"
  source: "真机 TTANCN2100002663 + tools/aitest harness/settings-open"
  affects: [compose-shell-migration]

- time: 2026-12-02T09:27:59
  kind: decision
  summary: Rewrote compiled_truth to the new best understanding
  source: "2026-12-02 真机验证后的修正"
  affects: [compose-shell-migration]

- time: 2026-12-02T10:01:34
  kind: evidence
  summary: "2026-12-02 真机 TTANCN2100002663 验证回退后的版本：settings-open PASS；compose-space PASS（editText=你，select 埋点 zone=2/li=0，crash 0）；uiautomator dump 恢复 et_playground 节点 bounds=[27,327][1409,510]；设置页 Compose 文案可见。证据在远端 aitest/evidence/2026-12-02T01-58-47-584Z。测试包为剥掉语音模型的 25MB 包，语音输入不可用属测试包限制。"
  source: tools/aitest harness.mjs run settings-open / compose-space
  affects: [compose-shell-migration]
