package dev.hwkbd.ime.playground

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import dev.hwkbd.ime.R
import dev.hwkbd.ime.keymap.KeyLayoutStore
import dev.hwkbd.ime.strategy.DirectInputMethod
import dev.hwkbd.ime.strategy.ImeRegistry
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 实验场:一个干净的输入框,专门用来试拼音/飞字/层切换/快捷键,
 * 下方可查看本输入法的运行日志(词库加载、飞字事件),方便真机反馈问题。
 *
 * ## 为什么这里仍是 XML/View,没有跟设置页一起迁 Compose(2026-12-02 真机验证推翻)
 *
 * 2026-12-01 曾把外壳换成 Compose、九个 EditText 通过 `AndroidViewBinding` 嵌进去。
 * 编译、单测、安装都过,但真机 `tools/aitest` 直接失效:
 *
 * - `dumpsys activity top -h` 里九个 EditText 都在、id 也对;
 * - **`uiautomator dump` 里一个都看不到**(它们被 ComposeView 的 accessibility 树吞掉);
 * - `dumpsys input_method` 的 `mServedView` 只到 `DecorView[PlaygroundActivity]`,
 *   不再是 `et_playground` —— `harness.focusMainField` 的首要判据永远失败;
 * - 主输入框 bounds 还从 y≈354 挪到 y≈102,写死的 tap(700,400) 也落空。
 *
 * E2E 的定位契约(`mServedView=.*et_playground` + `uiautomator resource-id`)要求这九个框
 * 是**顶层 View 体系里的真实 EditText**,不是 Compose 里的 interop View。于是整页回退到
 * View 实现。设置页/探测页没有这个契约,仍用 Compose。
 */
class PlaygroundActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playground)
        // 实验场不需要任何自动填充:整窗禁用。密码框聚焦时 GMS 仍会弹数据集选择器抢焦点,
        // 字段级 importantForAutofill="no" 压不住,升级到窗口级(实验场是调试工具,禁了无副作用)
        window.decorView.importantForAutofill =
            android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        val et = findViewById<EditText>(R.id.et_playground)
        val logView = findViewById<TextView>(R.id.tv_play_log)

        findViewById<Button>(R.id.btn_play_clear).setOnClickListener { et.setText("") }
        findViewById<Button>(R.id.btn_play_paste_log).setOnClickListener {
            logView.text = readRecentImeLog()
        }
        // L1-L5 键位总览:三层物理映射 + L4 各输入框类型的实际显示键 + L5 说明
        findViewById<Button>(R.id.btn_play_keymap).setOnClickListener {
            logView.text = KeymapOverview.build(
                KeyLayoutStore.load(this),
                ImeRegistry.builtin().registerMethod(DirectInputMethod),
            )
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        android.util.Log.i("Playground", "touch act=${ev.actionMasked} src=0x${Integer.toHexString(ev.source)} x=${ev.x.toInt()} y=${ev.y.toInt()}")
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        android.util.Log.i("Playground", "generic act=${ev.actionMasked} src=0x${Integer.toHexString(ev.source)} x=${ev.x.toInt()} y=${ev.y.toInt()}")
        return super.dispatchGenericMotionEvent(ev)
    }

    /** logcat -d 抓本应用最近的 ImeService 日志(需要 adb 才能拿全,这里尽力而为)。 */
    private fun readRecentImeLog(): String = try {
        val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-s", "ImeService:*", "-t", "100"))
        val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
        process.waitFor()
        if (out.isBlank()) "无日志(logcat 不可用或为空)" else out.takeLast(4000)
    } catch (e: Exception) {
        "读取日志失败:${e.message}\n(完整日志请用 adb logcat -s ImeService)"
    }
}
