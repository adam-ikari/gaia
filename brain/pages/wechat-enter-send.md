---
id: wechat-enter-send
title: "微信回车发送:动作键通路 + 默认关的开关"
category: decision
status: archived
tags: [ime, enter, wechat, settings]
created: "2026-12-08T18:11:47"
updated: "2026-12-14T18:12:37"
---

<!-- compiled_truth -->
## 决定

- 设置开关「微信回车发送」(`enter_send_wechat`,默认关),只在目标包名 `com.tencent.mm` 时生效
  (`ImeService.syncEnterSend`,由 `onStartInput` 与偏好变更两处同步)。
- 开启后空闲回车不走裸 Enter,而是 `InputConnection.performEditorAction(...)`
  (`ImeHost.sendEditorAction`):输入框声明了动作(SEARCH/DONE 等)就用声明值,
  否则补 `IME_ACTION_SEND`。
- **Shift+回车保留换行**;组词中回车仍是先上屏原字母,不发送。
- 状态机只认 `ImeController.enterSendEnabled` 这个布尔,不认 App 包名。

## 为什么走 performEditorAction

多行 EditText(IM 聊天框的常见配法 `textMultiLine|actionSend|flagNoEnterAction`)下,
裸回车进 TextView 的按键处理只会换行,到不了发送逻辑。`performEditorAction` 在 TextView 上
经 `EditableInputConnection.performEditorAction` → `TextView.onEditorAction` →
`OnEditorActionListener`,多行也收得到;actionCode 由 IME 显式给出,不依赖
`getActionIdForEnterEvent()` 在多行时把动作折成 `IME_NULL`。

## 边界与未验证

- 微信聊天框的 imeOptions 是**推断**(未拆包);**真机未验证**。
- 与微信自己的「回车键发送消息」设置的关系未验证:若微信只在那个设置打开时才响应
  SEND,本开关单独开可能无效。
- 别的 App 不走这条路(按包名收窄),回车行为不变。


## Timeline

- time: 2026-12-08T18:11:47
  kind: decision
  summary: "Created this page: 微信回车发送:动作键通路 + 默认关的开关"
  source: "2026-12-08 用户「增加按回车在微信里直接发送的功能,并且这个功能做一个开关选项」"
  affects: [wechat-enter-send]

- time: 2026-12-08T18:12:00
  kind: decision
  summary: "微信回车发送:IME 侧用 performEditorAction,开关默认关,Shift+回车换行"
  source: brain update-truth
  affects: [wechat-enter-send]

- time: 2026-12-14T18:12:37
  kind: reversal
  summary: "2026-12-14 用户:「微信回车发送不需要输入法做什么工作」,删除该功能:enter_send_wechat 开关、enterSendEnabled、ImeHost.sendEditorAction、ImeService.syncEnterSend 与相关测试一并移除。微信自己在设置里就能回车发送。"
  source: brain archive-page
  affects: [wechat-enter-send]
