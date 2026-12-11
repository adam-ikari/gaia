package dev.hwkbd.ime.probe

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hwkbd.ime.ImeRuntime
import dev.hwkbd.ime.R
import dev.hwkbd.ime.service.ImeService

/**
 * 真机按键探测：在 Activity 层拦截全部 KeyEvent / 通用 MotionEvent，
 * 实时列出 keycode/scanCode/meta，用于确认 Titan 2 上 Sym/Fn/方向键的真实键值，
 * 并可一键把探测到的键设为 Sym 键。
 *
 * UI 从 XML 换成 Compose（2026-12-01），但事件拦截链没动：
 * `dispatchKeyEvent` / `dispatchGenericMotionEvent` / `dispatchTouchEvent` 仍在 Activity 层，
 * 先把事件记下来再决定要不要消费 —— 探测页必须比任何 View 都先看到物理键。
 */
class KeyProbeActivity : AppCompatActivity() {

    private var log by mutableStateOf("")
    private var lastKeyCode by mutableIntStateOf(-1)
    private var symCode by mutableIntStateOf(KeyEvent.KEYCODE_SYM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ImeRuntime.init(this)
        render()
        setContent { ProbeScreen() }
    }

    @Composable
    private fun ProbeScreen() {
        val context = LocalContext.current
        val light = androidx.compose.material3.lightColorScheme(
            background = colorResource(R.color.app_window_bg),
            surface = colorResource(R.color.app_window_bg),
        )
        val dark = androidx.compose.material3.darkColorScheme(
            background = colorResource(R.color.app_window_bg),
            surface = colorResource(R.color.app_window_bg),
        )
        MaterialTheme(
            colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) dark else light,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.probe_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.probe_sym_current, symCode, KeyEvent.keyCodeToString(symCode)),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Button(
                            onClick = {
                                if (lastKeyCode <= 0) {
                                    Toast.makeText(context, R.string.probe_hint, Toast.LENGTH_SHORT).show()
                                } else {
                                    ImeRuntime.prefs.edit()
                                        .putInt(ImeService.PREF_SYM_KEYCODE, lastKeyCode).apply()
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.probe_sym_set, lastKeyCode),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    render()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.probe_set_sym)) }
                        Button(
                            onClick = {
                                ImeRuntime.prefs.edit()
                                    .putInt(ImeService.PREF_SYM_KEYCODE, KeyEvent.KEYCODE_SYM).apply()
                                render()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.probe_reset_sym)) }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                log = ""
                                lastKeyCode = -1
                                render()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.probe_clear)) }
                        Button(
                            onClick = {
                                startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, log)
                                        },
                                        getString(R.string.probe_share),
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.probe_share)) }
                    }
                    Text(
                        text = log,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp),
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            lastKeyCode = event.keyCode
            appendLine(
                "KEY %s code=%d(%s) scan=%d meta=0x%x rep=%d dev=%s".format(
                    if (event.action == KeyEvent.ACTION_DOWN) "↓" else "↑",
                    event.keyCode,
                    KeyEvent.keyCodeToString(event.keyCode),
                    event.scanCode,
                    event.metaState,
                    event.repeatCount,
                    event.device?.name ?: "?",
                )
            )
        }
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_HOME) {
            return super.dispatchKeyEvent(event)
        }
        return true // 消费，避免导航副作用
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        appendLine("GENERIC act=%d src=0x%x x=%d y=%d".format(ev.actionMasked, ev.source, ev.x.toInt(), ev.y.toInt()))
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        appendLine("TOUCH act=%d src=0x%x x=%d y=%d".format(ev.actionMasked, ev.source, ev.x.toInt(), ev.y.toInt()))
        return super.dispatchTouchEvent(ev)
    }

    private fun appendLine(s: String) {
        log += s + "\n"
    }

    private fun render() {
        symCode = ImeRuntime.prefs.getInt(ImeService.PREF_SYM_KEYCODE, KeyEvent.KEYCODE_SYM)
    }
}
